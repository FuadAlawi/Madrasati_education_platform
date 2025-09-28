package com.madrasati.reliability;

import java.io.*;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;
import java.util.logging.Level;

/**
 * Assignment Service for Madrasati Education Platform
 * Handles file submission with comprehensive input validation and reliability features
 */
public class AssignmentService {
    private static final Logger logger = Logger.getLogger(AssignmentService.class.getName());
    
    // Configuration constants
    private static final long MAX_FILE_SIZE = 50 * 1024 * 1024; // 50MB
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(".pdf", ".doc", ".docx", ".txt", ".jpg", ".png");
    private static final int MAX_RETRY_ATTEMPTS = 3;
    private static final int TIMEOUT_SECONDS = 30;
    
    // Metrics tracking
    private int totalSubmissions = 0;
    private int successfulSubmissions = 0;
    private int failedSubmissions = 0;
    private List<Long> processingTimes = new ArrayList<>();
    
    /**
     * Submit assignment with comprehensive validation and error handling
     */
    public CompletableFuture<SubmissionResult> submitAssignment(String studentId, String assignmentId, 
                                                               String filePath, Map<String, String> metadata) {
        long startTime = System.currentTimeMillis();
        totalSubmissions++;
        
        return CompletableFuture.supplyAsync(() -> {
            try {
                // Input validation
                ValidationResult validation = validateSubmission(studentId, assignmentId, filePath, metadata);
                if (!validation.isValid()) {
                    failedSubmissions++;
                    return new SubmissionResult(false, validation.getErrorMessage(), null);
                }
                
                // Process submission with retry logic
                return processSubmissionWithRetry(studentId, assignmentId, filePath, metadata, startTime);
                
            } catch (Exception e) {
                failedSubmissions++;
                logger.log(Level.SEVERE, "Unexpected error during submission", e);
                return new SubmissionResult(false, "Internal server error: " + e.getMessage(), null);
            }
        }).orTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
          .exceptionally(throwable -> {
              failedSubmissions++;
              logger.log(Level.WARNING, "Submission timeout or error", throwable);
              return new SubmissionResult(false, "Submission timeout or error: " + throwable.getMessage(), null);
          });
    }
    
    /**
     * Comprehensive input validation
     */
    private ValidationResult validateSubmission(String studentId, String assignmentId, 
                                              String filePath, Map<String, String> metadata) {
        // Validate student ID
        if (studentId == null || studentId.trim().isEmpty()) {
            return new ValidationResult(false, "Student ID is required");
        }
        if (!studentId.matches("^[A-Za-z0-9]{6,12}$")) {
            return new ValidationResult(false, "Invalid student ID format");
        }
        
        // Validate assignment ID
        if (assignmentId == null || assignmentId.trim().isEmpty()) {
            return new ValidationResult(false, "Assignment ID is required");
        }
        if (!assignmentId.matches("^ASG[0-9]{4,8}$")) {
            return new ValidationResult(false, "Invalid assignment ID format");
        }
        
        // Validate file path
        if (filePath == null || filePath.trim().isEmpty()) {
            return new ValidationResult(false, "File path is required");
        }
        
        Path file = Paths.get(filePath);
        if (!Files.exists(file)) {
            return new ValidationResult(false, "File does not exist");
        }
        
        // Validate file size
        try {
            long fileSize = Files.size(file);
            if (fileSize > MAX_FILE_SIZE) {
                return new ValidationResult(false, "File size exceeds maximum limit of 50MB");
            }
            if (fileSize == 0) {
                return new ValidationResult(false, "File is empty");
            }
        } catch (IOException e) {
            return new ValidationResult(false, "Cannot read file size");
        }
        
        // Validate file extension
        String fileName = file.getFileName().toString().toLowerCase();
        boolean validExtension = ALLOWED_EXTENSIONS.stream()
            .anyMatch(ext -> fileName.endsWith(ext));
        if (!validExtension) {
            return new ValidationResult(false, "File type not allowed. Allowed types: " + ALLOWED_EXTENSIONS);
        }
        
        // Validate metadata
        if (metadata != null) {
            for (Map.Entry<String, String> entry : metadata.entrySet()) {
                if (entry.getKey() == null || entry.getValue() == null) {
                    return new ValidationResult(false, "Metadata contains null values");
                }
                if (entry.getKey().length() > 100 || entry.getValue().length() > 500) {
                    return new ValidationResult(false, "Metadata values too long");
                }
            }
        }
        
        return new ValidationResult(true, "Validation successful");
    }
    
    /**
     * Process submission with retry logic
     */
    private SubmissionResult processSubmissionWithRetry(String studentId, String assignmentId, 
                                                       String filePath, Map<String, String> metadata, 
                                                       long startTime) {
        Exception lastException = null;
        
        for (int attempt = 1; attempt <= MAX_RETRY_ATTEMPTS; attempt++) {
            try {
                logger.info(String.format("Processing submission attempt %d for student %s, assignment %s", 
                           attempt, studentId, assignmentId));
                
                // Simulate processing logic
                String submissionId = processSubmission(studentId, assignmentId, filePath, metadata);
                
                // Record success metrics
                successfulSubmissions++;
                long processingTime = System.currentTimeMillis() - startTime;
                processingTimes.add(processingTime);
                
                logger.info(String.format("Submission successful: %s (processed in %dms)", 
                           submissionId, processingTime));
                
                return new SubmissionResult(true, "Submission successful", submissionId);
                
            } catch (Exception e) {
                lastException = e;
                logger.log(Level.WARNING, String.format("Submission attempt %d failed", attempt), e);
                
                if (attempt < MAX_RETRY_ATTEMPTS) {
                    try {
                        Thread.sleep(1000 * attempt); // Exponential backoff
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        }
        
        failedSubmissions++;
        return new SubmissionResult(false, "Submission failed after " + MAX_RETRY_ATTEMPTS + 
                                  " attempts: " + lastException.getMessage(), null);
    }
    
    /**
     * Core submission processing logic
     */
    private String processSubmission(String studentId, String assignmentId, String filePath, 
                                   Map<String, String> metadata) throws IOException {
        // Generate unique submission ID
        String submissionId = "SUB" + System.currentTimeMillis() + "_" + studentId;
        
        // Create submission directory
        Path submissionDir = Paths.get("submissions", studentId, assignmentId);
        Files.createDirectories(submissionDir);
        
        // Copy file to submission directory
        Path sourceFile = Paths.get(filePath);
        Path targetFile = submissionDir.resolve(submissionId + "_" + sourceFile.getFileName());
        Files.copy(sourceFile, targetFile, StandardCopyOption.REPLACE_EXISTING);
        
        // Create submission metadata file
        Path metadataFile = submissionDir.resolve(submissionId + "_metadata.txt");
        try (PrintWriter writer = new PrintWriter(Files.newBufferedWriter(metadataFile))) {
            writer.println("Submission ID: " + submissionId);
            writer.println("Student ID: " + studentId);
            writer.println("Assignment ID: " + assignmentId);
            writer.println("Submission Time: " + LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
            writer.println("Original File: " + sourceFile.getFileName());
            writer.println("File Size: " + Files.size(sourceFile) + " bytes");
            
            if (metadata != null) {
                writer.println("Additional Metadata:");
                metadata.forEach((key, value) -> writer.println("  " + key + ": " + value));
            }
        }
        
        // Simulate database storage
        logger.info("Stored submission in database: " + submissionId);
        
        return submissionId;
    }
    
    /**
     * Get service metrics for monitoring
     */
    public ServiceMetrics getMetrics() {
        double successRate = totalSubmissions > 0 ? 
            (double) successfulSubmissions / totalSubmissions * 100 : 0;
        
        double avgProcessingTime = processingTimes.isEmpty() ? 0 :
            processingTimes.stream().mapToLong(Long::longValue).average().orElse(0);
        
        return new ServiceMetrics(totalSubmissions, successfulSubmissions, failedSubmissions, 
                                successRate, avgProcessingTime);
    }
    
    // Supporting classes
    public static class ValidationResult {
        private final boolean valid;
        private final String errorMessage;
        
        public ValidationResult(boolean valid, String errorMessage) {
            this.valid = valid;
            this.errorMessage = errorMessage;
        }
        
        public boolean isValid() { return valid; }
        public String getErrorMessage() { return errorMessage; }
    }
    
    public static class SubmissionResult {
        private final boolean success;
        private final String message;
        private final String submissionId;
        
        public SubmissionResult(boolean success, String message, String submissionId) {
            this.success = success;
            this.message = message;
            this.submissionId = submissionId;
        }
        
        public boolean isSuccess() { return success; }
        public String getMessage() { return message; }
        public String getSubmissionId() { return submissionId; }
        
        @Override
        public String toString() {
            return String.format("SubmissionResult{success=%s, message='%s', submissionId='%s'}", 
                               success, message, submissionId);
        }
    }
    
    public static class ServiceMetrics {
        private final int totalSubmissions;
        private final int successfulSubmissions;
        private final int failedSubmissions;
        private final double successRate;
        private final double avgProcessingTime;
        
        public ServiceMetrics(int total, int successful, int failed, double successRate, double avgTime) {
            this.totalSubmissions = total;
            this.successfulSubmissions = successful;
            this.failedSubmissions = failed;
            this.successRate = successRate;
            this.avgProcessingTime = avgTime;
        }
        
        @Override
        public String toString() {
            return String.format("ServiceMetrics{total=%d, successful=%d, failed=%d, successRate=%.2f%%, avgTime=%.2fms}", 
                               totalSubmissions, successfulSubmissions, failedSubmissions, successRate, avgProcessingTime);
        }
    }
    
    // CLI interface for testing
    public static void main(String[] args) {
        AssignmentService service = new AssignmentService();
        Scanner scanner = new Scanner(System.in);
        
        System.out.println("=== Madrasati Assignment Service ===");
        System.out.println("Commands: submit, metrics, exit");
        
        while (true) {
            System.out.print("\n> ");
            String command = scanner.nextLine().trim().toLowerCase();
            
            switch (command) {
                case "submit":
                    handleSubmitCommand(service, scanner);
                    break;
                case "metrics":
                    System.out.println(service.getMetrics());
                    break;
                case "exit":
                    System.out.println("Goodbye!");
                    return;
                default:
                    System.out.println("Unknown command. Available: submit, metrics, exit");
            }
        }
    }
    
    private static void handleSubmitCommand(AssignmentService service, Scanner scanner) {
        try {
            System.out.print("Student ID: ");
            String studentId = scanner.nextLine().trim();
            
            System.out.print("Assignment ID: ");
            String assignmentId = scanner.nextLine().trim();
            
            System.out.print("File path: ");
            String filePath = scanner.nextLine().trim();
            
            Map<String, String> metadata = new HashMap<>();
            metadata.put("submissionMethod", "CLI");
            metadata.put("userAgent", "AssignmentService/1.0");
            
            CompletableFuture<SubmissionResult> future = service.submitAssignment(studentId, assignmentId, filePath, metadata);
            SubmissionResult result = future.get();
            
            System.out.println("Result: " + result);
            
        } catch (Exception e) {
            System.out.println("Error: " + e.getMessage());
        }
    }
}
