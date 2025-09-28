"""
Locust Load Testing Script for Madrasati Education Platform
Simulates 10,000 concurrent students logging in and submitting assignments
"""

import json
import random
import time
from locust import HttpUser, task, between, events
from locust.exception import RescheduleTask
import hashlib
import base64

class MadrasatiStudent(HttpUser):
    """
    Simulates a student user on the Madrasati platform
    """
    wait_time = between(1, 5)  # Wait 1-5 seconds between tasks
    
    def on_start(self):
        """Initialize student data when user starts"""
        self.student_id = f"STU{random.randint(100000, 999999)}"
        self.full_name = f"Student {random.choice(['Ahmed', 'Fatima', 'Omar', 'Aisha', 'Hassan', 'Maryam'])}"
        self.email = f"{self.student_id.lower()}@student.madrasati.edu"
        self.password = "student123"
        self.session_token = None
        self.access_token = None
        self.logged_in = False
        
        # Assignment data
        self.assignments = [
            {"id": "ASG001", "subject": "Mathematics", "type": "homework"},
            {"id": "ASG002", "subject": "Science", "type": "project"},
            {"id": "ASG003", "subject": "Arabic", "type": "essay"},
            {"id": "ASG004", "subject": "English", "type": "reading"},
            {"id": "ASG005", "subject": "History", "type": "research"}
        ]
        
        # Exam data
        self.exams = [
            {"id": "EXAM001", "subject": "Mathematics", "duration": 120},
            {"id": "EXAM002", "subject": "Science", "duration": 90},
            {"id": "EXAM003", "subject": "Arabic", "duration": 100}
        ]
        
        print(f"Student {self.student_id} initialized")
    
    def on_stop(self):
        """Cleanup when user stops"""
        if self.logged_in:
            self.logout()
        print(f"Student {self.student_id} session ended")
    
    @task(10)
    def login(self):
        """
        Student login task - highest priority
        Weight: 10 (most frequent task)
        """
        if self.logged_in:
            return
        
        login_data = {
            "identifier": self.student_id,
            "password": self.password,
            "userType": "student",
            "clientInfo": "Locust-LoadTest"
        }
        
        with self.client.post("/api/auth/login", 
                             json=login_data,
                             catch_response=True,
                             name="Student Login") as response:
            
            if response.status_code == 200:
                try:
                    result = response.json()
                    if result.get("success"):
                        self.session_token = result.get("sessionId")
                        self.access_token = result.get("accessToken")
                        self.logged_in = True
                        response.success()
                        print(f"Student {self.student_id} logged in successfully")
                    else:
                        response.failure(f"Login failed: {result.get('message', 'Unknown error')}")
                except json.JSONDecodeError:
                    response.failure("Invalid JSON response")
            else:
                response.failure(f"HTTP {response.status_code}")
    
    @task(8)
    def submit_assignment(self):
        """
        Submit assignment task
        Weight: 8 (high frequency)
        """
        if not self.logged_in:
            raise RescheduleTask()
        
        assignment = random.choice(self.assignments)
        
        # Simulate file upload
        file_data = {
            "studentId": self.student_id,
            "assignmentId": assignment["id"],
            "subject": assignment["subject"],
            "submissionType": assignment["type"],
            "fileSize": random.randint(1024, 5242880),  # 1KB to 5MB
            "fileName": f"{assignment['subject']}_assignment_{self.student_id}.pdf",
            "metadata": {
                "submissionMethod": "web",
                "browserInfo": "Chrome/91.0",
                "timestamp": int(time.time())
            }
        }
        
        headers = {
            "Authorization": f"Bearer {self.access_token}",
            "Session-ID": self.session_token
        }
        
        with self.client.post("/api/assignments/submit",
                             json=file_data,
                             headers=headers,
                             catch_response=True,
                             name="Submit Assignment") as response:
            
            if response.status_code == 200:
                try:
                    result = response.json()
                    if result.get("success"):
                        response.success()
                        print(f"Student {self.student_id} submitted assignment {assignment['id']}")
                    else:
                        response.failure(f"Submission failed: {result.get('message')}")
                except json.JSONDecodeError:
                    response.failure("Invalid JSON response")
            elif response.status_code == 401:
                self.logged_in = False
                response.failure("Authentication expired")
            else:
                response.failure(f"HTTP {response.status_code}")
    
    @task(6)
    def take_exam(self):
        """
        Take exam task - simulates exam submission
        Weight: 6 (medium-high frequency)
        """
        if not self.logged_in:
            raise RescheduleTask()
        
        exam = random.choice(self.exams)
        
        # Simulate exam answers
        answers = []
        for i in range(random.randint(10, 30)):  # 10-30 questions
            answers.append({
                "questionId": f"Q{i+1}",
                "answer": random.choice(["A", "B", "C", "D"]),
                "timeSpent": random.randint(30, 180)  # 30 seconds to 3 minutes per question
            })
        
        exam_data = {
            "studentId": self.student_id,
            "examId": exam["id"],
            "answers": answers,
            "totalTime": sum(answer["timeSpent"] for answer in answers),
            "submissionTime": int(time.time())
        }
        
        headers = {
            "Authorization": f"Bearer {self.access_token}",
            "Session-ID": self.session_token
        }
        
        with self.client.post("/api/exams/submit",
                             json=exam_data,
                             headers=headers,
                             catch_response=True,
                             name="Submit Exam") as response:
            
            if response.status_code == 200:
                try:
                    result = response.json()
                    if result.get("success"):
                        response.success()
                        print(f"Student {self.student_id} submitted exam {exam['id']}")
                    else:
                        response.failure(f"Exam submission failed: {result.get('message')}")
                except json.JSONDecodeError:
                    response.failure("Invalid JSON response")
            elif response.status_code == 401:
                self.logged_in = False
                response.failure("Authentication expired")
            else:
                response.failure(f"HTTP {response.status_code}")
    
    @task(4)
    def view_grades(self):
        """
        View grades task
        Weight: 4 (medium frequency)
        """
        if not self.logged_in:
            raise RescheduleTask()
        
        headers = {
            "Authorization": f"Bearer {self.access_token}",
            "Session-ID": self.session_token
        }
        
        with self.client.get(f"/api/students/{self.student_id}/grades",
                            headers=headers,
                            catch_response=True,
                            name="View Grades") as response:
            
            if response.status_code == 200:
                try:
                    result = response.json()
                    response.success()
                    print(f"Student {self.student_id} viewed grades")
                except json.JSONDecodeError:
                    response.failure("Invalid JSON response")
            elif response.status_code == 401:
                self.logged_in = False
                response.failure("Authentication expired")
            else:
                response.failure(f"HTTP {response.status_code}")
    
    @task(3)
    def download_materials(self):
        """
        Download course materials task
        Weight: 3 (medium frequency)
        """
        if not self.logged_in:
            raise RescheduleTask()
        
        subjects = ["Mathematics", "Science", "Arabic", "English", "History"]
        subject = random.choice(subjects)
        material_type = random.choice(["lecture", "slides", "worksheet", "reference"])
        
        headers = {
            "Authorization": f"Bearer {self.access_token}",
            "Session-ID": self.session_token
        }
        
        with self.client.get(f"/api/materials/{subject}/{material_type}",
                            headers=headers,
                            catch_response=True,
                            name="Download Materials") as response:
            
            if response.status_code == 200:
                response.success()
                print(f"Student {self.student_id} downloaded {subject} {material_type}")
            elif response.status_code == 401:
                self.logged_in = False
                response.failure("Authentication expired")
            else:
                response.failure(f"HTTP {response.status_code}")
    
    @task(2)
    def check_announcements(self):
        """
        Check announcements task
        Weight: 2 (low-medium frequency)
        """
        if not self.logged_in:
            raise RescheduleTask()
        
        headers = {
            "Authorization": f"Bearer {self.access_token}",
            "Session-ID": self.session_token
        }
        
        with self.client.get("/api/announcements",
                            headers=headers,
                            catch_response=True,
                            name="Check Announcements") as response:
            
            if response.status_code == 200:
                response.success()
            elif response.status_code == 401:
                self.logged_in = False
                response.failure("Authentication expired")
            else:
                response.failure(f"HTTP {response.status_code}")
    
    @task(1)
    def logout(self):
        """
        Logout task
        Weight: 1 (lowest frequency)
        """
        if not self.logged_in:
            return
        
        headers = {
            "Authorization": f"Bearer {self.access_token}",
            "Session-ID": self.session_token
        }
        
        with self.client.post("/api/auth/logout",
                             headers=headers,
                             catch_response=True,
                             name="Student Logout") as response:
            
            if response.status_code == 200:
                self.logged_in = False
                self.session_token = None
                self.access_token = None
                response.success()
                print(f"Student {self.student_id} logged out")
            else:
                response.failure(f"HTTP {response.status_code}")

class MadrasatiTeacher(HttpUser):
    """
    Simulates a teacher user on the Madrasati platform
    Lower frequency than students
    """
    wait_time = between(5, 15)  # Teachers have longer wait times
    weight = 1  # Much lower weight than students
    
    def on_start(self):
        """Initialize teacher data"""
        self.teacher_id = f"teacher{random.randint(1, 100)}@madrasati.edu"
        self.password = "teacher123"
        self.session_token = None
        self.access_token = None
        self.logged_in = False
        
        print(f"Teacher {self.teacher_id} initialized")
    
    @task(5)
    def login(self):
        """Teacher login"""
        if self.logged_in:
            return
        
        login_data = {
            "identifier": self.teacher_id,
            "password": self.password,
            "userType": "teacher",
            "clientInfo": "Locust-LoadTest-Teacher"
        }
        
        with self.client.post("/api/auth/login",
                             json=login_data,
                             catch_response=True,
                             name="Teacher Login") as response:
            
            if response.status_code == 200:
                try:
                    result = response.json()
                    if result.get("success"):
                        self.session_token = result.get("sessionId")
                        self.access_token = result.get("accessToken")
                        self.logged_in = True
                        response.success()
                except json.JSONDecodeError:
                    response.failure("Invalid JSON response")
            else:
                response.failure(f"HTTP {response.status_code}")
    
    @task(3)
    def grade_assignments(self):
        """Grade student assignments"""
        if not self.logged_in:
            raise RescheduleTask()
        
        headers = {
            "Authorization": f"Bearer {self.access_token}",
            "Session-ID": self.session_token
        }
        
        grade_data = {
            "assignmentId": f"ASG{random.randint(1, 5):03d}",
            "studentId": f"STU{random.randint(100000, 999999)}",
            "grade": random.randint(60, 100),
            "feedback": "Good work! Keep it up."
        }
        
        with self.client.post("/api/assignments/grade",
                             json=grade_data,
                             headers=headers,
                             catch_response=True,
                             name="Grade Assignment") as response:
            
            if response.status_code == 200:
                response.success()
            elif response.status_code == 401:
                self.logged_in = False
                response.failure("Authentication expired")
            else:
                response.failure(f"HTTP {response.status_code}")

# Event handlers for custom metrics
@events.request.add_listener
def on_request(request_type, name, response_time, response_length, exception, context, **kwargs):
    """Custom request handler for detailed metrics"""
    if exception:
        print(f"Request failed: {name} - {exception}")

@events.test_start.add_listener
def on_test_start(environment, **kwargs):
    """Test start handler"""
    print("=== Madrasati Load Test Started ===")
    print(f"Target host: {environment.host}")
    print("Simulating concurrent student logins and assignment submissions")

@events.test_stop.add_listener
def on_test_stop(environment, **kwargs):
    """Test stop handler with summary"""
    print("=== Madrasati Load Test Completed ===")
    
    stats = environment.stats
    print(f"Total requests: {stats.total.num_requests}")
    print(f"Failed requests: {stats.total.num_failures}")
    print(f"Average response time: {stats.total.avg_response_time:.2f}ms")
    print(f"Max response time: {stats.total.max_response_time}ms")
    print(f"Requests per second: {stats.total.current_rps:.2f}")
    
    # Print detailed stats for each endpoint
    print("\nDetailed endpoint statistics:")
    for name, stat in stats.entries.items():
        if stat.num_requests > 0:
            print(f"  {name}:")
            print(f"    Requests: {stat.num_requests}")
            print(f"    Failures: {stat.num_failures}")
            print(f"    Avg time: {stat.avg_response_time:.2f}ms")
            print(f"    Min time: {stat.min_response_time}ms")
            print(f"    Max time: {stat.max_response_time}ms")

# Custom user classes with different weights
class StudentUser(MadrasatiStudent):
    """Student user with high weight"""
    weight = 95  # 95% of users are students

class TeacherUser(MadrasatiTeacher):
    """Teacher user with low weight"""
    weight = 5   # 5% of users are teachers

if __name__ == "__main__":
    """
    Run this script with Locust:
    
    For 10,000 concurrent users:
    locust -f locustfile.py --host=http://localhost:8080 -u 10000 -r 100 -t 300s
    
    Parameters:
    -u 10000: 10,000 concurrent users
    -r 100: Spawn 100 users per second
    -t 300s: Run for 5 minutes
    
    For web UI:
    locust -f locustfile.py --host=http://localhost:8080
    Then open http://localhost:8089
    """
    print("Locust script loaded. Use 'locust -f locustfile.py --host=<target_host>' to run.")
    print("Example: locust -f locustfile.py --host=http://localhost:8080 -u 10000 -r 100")
