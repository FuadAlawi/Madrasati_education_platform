package com.madrasati.reliability;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import java.util.logging.Logger;
import java.util.logging.Level;

/**
 * Circuit Breaker implementation for Madrasati Exam Service
 * Provides fault tolerance and prevents cascading failures
 */
public class CircuitBreaker {
    private static final Logger logger = Logger.getLogger(CircuitBreaker.class.getName());
    
    // Circuit breaker states
    public enum State {
        CLOSED,    // Normal operation
        OPEN,      // Circuit is open, calls are failing fast
        HALF_OPEN  // Testing if service has recovered
    }
    
    // Configuration
    private final String name;
    private final int failureThreshold;
    private final int successThreshold;
    private final long timeoutDuration;
    private final long retryTimePeriod;
    private final ExecutorService executorService;
    
    // State management
    private final AtomicReference<State> state = new AtomicReference<>(State.CLOSED);
    private final AtomicInteger failureCount = new AtomicInteger(0);
    private final AtomicInteger successCount = new AtomicInteger(0);
    private final AtomicLong lastFailureTime = new AtomicLong(0);
    private final AtomicLong nextAttemptTime = new AtomicLong(0);
    
    // Metrics
    private final AtomicLong totalCalls = new AtomicLong(0);
    private final AtomicLong successfulCalls = new AtomicLong(0);
    private final AtomicLong failedCalls = new AtomicLong(0);
    private final AtomicLong rejectedCalls = new AtomicLong(0);
    
    /**
     * Constructor with default configuration
     */
    public CircuitBreaker(String name) {
        this(name, 5, 3, 10000, 60000);
    }
    
    /**
     * Constructor with custom configuration
     */
    public CircuitBreaker(String name, int failureThreshold, int successThreshold, 
                         long timeoutDuration, long retryTimePeriod) {
        this.name = name;
        this.failureThreshold = failureThreshold;
        this.successThreshold = successThreshold;
        this.timeoutDuration = timeoutDuration;
        this.retryTimePeriod = retryTimePeriod;
        this.executorService = Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "CircuitBreaker-" + name);
            t.setDaemon(true);
            return t;
        });
        
        logger.info(String.format("Circuit breaker '%s' initialized with failureThreshold=%d, successThreshold=%d, timeout=%dms, retryPeriod=%dms", 
                   name, failureThreshold, successThreshold, timeoutDuration, retryTimePeriod));
    }
    
    /**
     * Execute a call through the circuit breaker
     */
    public <T> CompletableFuture<T> call(Supplier<T> supplier) {
        totalCalls.incrementAndGet();
        
        State currentState = state.get();
        
        // Check if circuit is open
        if (currentState == State.OPEN) {
            if (System.currentTimeMillis() < nextAttemptTime.get()) {
                rejectedCalls.incrementAndGet();
                logger.warning(String.format("Circuit breaker '%s' is OPEN - rejecting call", name));
                return CompletableFuture.failedFuture(
                    new CircuitBreakerOpenException("Circuit breaker is OPEN for service: " + name));
            } else {
                // Try to transition to HALF_OPEN
                if (state.compareAndSet(State.OPEN, State.HALF_OPEN)) {
                    logger.info(String.format("Circuit breaker '%s' transitioning from OPEN to HALF_OPEN", name));
                    successCount.set(0);
                }
            }
        }
        
        // Execute the call
        return CompletableFuture.supplyAsync(() -> {
            try {
                T result = supplier.get();
                onSuccess();
                return result;
            } catch (Exception e) {
                onFailure();
                throw new RuntimeException(e);
            }
        }, executorService)
        .orTimeout(timeoutDuration, TimeUnit.MILLISECONDS)
        .exceptionally(throwable -> {
            if (throwable instanceof TimeoutException) {
                onTimeout();
                throw new RuntimeException("Call timeout after " + timeoutDuration + "ms", throwable);
            } else {
                throw new RuntimeException(throwable);
            }
        });
    }
    
    /**
     * Execute a call with custom timeout
     */
    public <T> CompletableFuture<T> call(Supplier<T> supplier, long customTimeout, TimeUnit timeUnit) {
        totalCalls.incrementAndGet();
        
        State currentState = state.get();
        
        if (currentState == State.OPEN) {
            if (System.currentTimeMillis() < nextAttemptTime.get()) {
                rejectedCalls.incrementAndGet();
                return CompletableFuture.failedFuture(
                    new CircuitBreakerOpenException("Circuit breaker is OPEN for service: " + name));
            } else {
                if (state.compareAndSet(State.OPEN, State.HALF_OPEN)) {
                    logger.info(String.format("Circuit breaker '%s' transitioning to HALF_OPEN", name));
                    successCount.set(0);
                }
            }
        }
        
        return CompletableFuture.supplyAsync(() -> {
            try {
                T result = supplier.get();
                onSuccess();
                return result;
            } catch (Exception e) {
                onFailure();
                throw new RuntimeException(e);
            }
        }, executorService)
        .orTimeout(customTimeout, timeUnit)
        .exceptionally(throwable -> {
            if (throwable instanceof TimeoutException) {
                onTimeout();
                throw new RuntimeException("Call timeout after " + customTimeout + " " + timeUnit, throwable);
            } else {
                throw new RuntimeException(throwable);
            }
        });
    }
    
    /**
     * Handle successful call
     */
    private void onSuccess() {
        successfulCalls.incrementAndGet();
        failureCount.set(0);
        
        State currentState = state.get();
        if (currentState == State.HALF_OPEN) {
            int currentSuccessCount = successCount.incrementAndGet();
            if (currentSuccessCount >= successThreshold) {
                if (state.compareAndSet(State.HALF_OPEN, State.CLOSED)) {
                    logger.info(String.format("Circuit breaker '%s' recovered - transitioning to CLOSED", name));
                    successCount.set(0);
                }
            }
        }
    }
    
    /**
     * Handle failed call
     */
    private void onFailure() {
        failedCalls.incrementAndGet();
        lastFailureTime.set(System.currentTimeMillis());
        
        int currentFailureCount = failureCount.incrementAndGet();
        State currentState = state.get();
        
        if (currentState == State.HALF_OPEN) {
            // Any failure in HALF_OPEN state should open the circuit
            if (state.compareAndSet(State.HALF_OPEN, State.OPEN)) {
                nextAttemptTime.set(System.currentTimeMillis() + retryTimePeriod);
                logger.warning(String.format("Circuit breaker '%s' failed in HALF_OPEN - opening circuit", name));
            }
        } else if (currentState == State.CLOSED && currentFailureCount >= failureThreshold) {
            // Transition from CLOSED to OPEN
            if (state.compareAndSet(State.CLOSED, State.OPEN)) {
                nextAttemptTime.set(System.currentTimeMillis() + retryTimePeriod);
                logger.warning(String.format("Circuit breaker '%s' failure threshold exceeded - opening circuit", name));
            }
        }
    }
    
    /**
     * Handle timeout
     */
    private void onTimeout() {
        failedCalls.incrementAndGet();
        logger.warning(String.format("Circuit breaker '%s' call timeout", name));
        onFailure(); // Treat timeout as failure
    }
    
    /**
     * Get current circuit breaker state
     */
    public State getState() {
        return state.get();
    }
    
    /**
     * Get circuit breaker metrics
     */
    public CircuitBreakerMetrics getMetrics() {
        long total = totalCalls.get();
        long successful = successfulCalls.get();
        long failed = failedCalls.get();
        long rejected = rejectedCalls.get();
        
        double successRate = total > 0 ? (double) successful / total * 100 : 0;
        double failureRate = total > 0 ? (double) failed / total * 100 : 0;
        double rejectionRate = total > 0 ? (double) rejected / total * 100 : 0;
        
        return new CircuitBreakerMetrics(name, state.get(), total, successful, failed, rejected,
                                       successRate, failureRate, rejectionRate, failureCount.get(),
                                       lastFailureTime.get(), nextAttemptTime.get());
    }
    
    /**
     * Reset circuit breaker to CLOSED state
     */
    public void reset() {
        state.set(State.CLOSED);
        failureCount.set(0);
        successCount.set(0);
        lastFailureTime.set(0);
        nextAttemptTime.set(0);
        logger.info(String.format("Circuit breaker '%s' manually reset to CLOSED state", name));
    }
    
    /**
     * Force circuit breaker to OPEN state
     */
    public void forceOpen() {
        state.set(State.OPEN);
        nextAttemptTime.set(System.currentTimeMillis() + retryTimePeriod);
        logger.warning(String.format("Circuit breaker '%s' manually forced to OPEN state", name));
    }
    
    /**
     * Shutdown the circuit breaker
     */
    public void shutdown() {
        executorService.shutdown();
        try {
            if (!executorService.awaitTermination(5, TimeUnit.SECONDS)) {
                executorService.shutdownNow();
            }
        } catch (InterruptedException e) {
            executorService.shutdownNow();
            Thread.currentThread().interrupt();
        }
        logger.info(String.format("Circuit breaker '%s' shutdown completed", name));
    }
    
    // Supporting classes
    public static class CircuitBreakerOpenException extends RuntimeException {
        public CircuitBreakerOpenException(String message) {
            super(message);
        }
    }
    
    public static class CircuitBreakerMetrics {
        private final String name;
        private final State state;
        private final long totalCalls;
        private final long successfulCalls;
        private final long failedCalls;
        private final long rejectedCalls;
        private final double successRate;
        private final double failureRate;
        private final double rejectionRate;
        private final int currentFailureCount;
        private final long lastFailureTime;
        private final long nextAttemptTime;
        
        public CircuitBreakerMetrics(String name, State state, long totalCalls, long successfulCalls,
                                   long failedCalls, long rejectedCalls, double successRate,
                                   double failureRate, double rejectionRate, int currentFailureCount,
                                   long lastFailureTime, long nextAttemptTime) {
            this.name = name;
            this.state = state;
            this.totalCalls = totalCalls;
            this.successfulCalls = successfulCalls;
            this.failedCalls = failedCalls;
            this.rejectedCalls = rejectedCalls;
            this.successRate = successRate;
            this.failureRate = failureRate;
            this.rejectionRate = rejectionRate;
            this.currentFailureCount = currentFailureCount;
            this.lastFailureTime = lastFailureTime;
            this.nextAttemptTime = nextAttemptTime;
        }
        
        // Getters
        public String getName() { return name; }
        public State getState() { return state; }
        public long getTotalCalls() { return totalCalls; }
        public long getSuccessfulCalls() { return successfulCalls; }
        public long getFailedCalls() { return failedCalls; }
        public long getRejectedCalls() { return rejectedCalls; }
        public double getSuccessRate() { return successRate; }
        public double getFailureRate() { return failureRate; }
        public double getRejectionRate() { return rejectionRate; }
        public int getCurrentFailureCount() { return currentFailureCount; }
        public long getLastFailureTime() { return lastFailureTime; }
        public long getNextAttemptTime() { return nextAttemptTime; }
        
        @Override
        public String toString() {
            return String.format("CircuitBreakerMetrics{name='%s', state=%s, total=%d, successful=%d, failed=%d, rejected=%d, successRate=%.2f%%, failureRate=%.2f%%, rejectionRate=%.2f%%, currentFailures=%d}", 
                               name, state, totalCalls, successfulCalls, failedCalls, rejectedCalls, 
                               successRate, failureRate, rejectionRate, currentFailureCount);
        }
    }
    
    /**
     * Exam Service simulation for demonstration
     */
    public static class ExamService {
        private final CircuitBreaker circuitBreaker;
        private volatile boolean serviceHealthy = true;
        private int callCount = 0;
        
        public ExamService() {
            this.circuitBreaker = new CircuitBreaker("ExamService", 3, 2, 5000, 30000);
        }
        
        public CompletableFuture<String> submitExamAnswer(String studentId, String examId, String answer) {
            return circuitBreaker.call(() -> {
                // Simulate service behavior
                callCount++;
                
                // Simulate intermittent failures
                if (!serviceHealthy || (callCount % 7 == 0)) {
                    throw new RuntimeException("Exam service temporarily unavailable");
                }
                
                // Simulate processing delay
                try {
                    Thread.sleep(100 + (int)(Math.random() * 200));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException("Processing interrupted");
                }
                
                return String.format("Answer submitted successfully for student %s, exam %s", studentId, examId);
            });
        }
        
        public CompletableFuture<String> getExamResults(String studentId, String examId) {
            return circuitBreaker.call(() -> {
                callCount++;
                
                if (!serviceHealthy) {
                    throw new RuntimeException("Results service unavailable");
                }
                
                // Simulate database lookup delay
                try {
                    Thread.sleep(50 + (int)(Math.random() * 100));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException("Lookup interrupted");
                }
                
                return String.format("Exam results for student %s, exam %s: Score 85/100", studentId, examId);
            });
        }
        
        public void setServiceHealthy(boolean healthy) {
            this.serviceHealthy = healthy;
            System.out.println("Exam service health set to: " + healthy);
        }
        
        public CircuitBreakerMetrics getMetrics() {
            return circuitBreaker.getMetrics();
        }
        
        public void resetCircuitBreaker() {
            circuitBreaker.reset();
        }
        
        public void shutdown() {
            circuitBreaker.shutdown();
        }
    }
    
    // CLI interface for testing
    public static void main(String[] args) {
        ExamService examService = new ExamService();
        Scanner scanner = new Scanner(System.in);
        
        System.out.println("=== Madrasati Circuit Breaker Demo ===");
        System.out.println("Commands: submit, results, health, metrics, reset, load, exit");
        System.out.println("The service will simulate failures every 7th call");
        
        while (true) {
            System.out.print("\n> ");
            String command = scanner.nextLine().trim().toLowerCase();
            
            switch (command) {
                case "submit":
                    handleSubmitCommand(examService, scanner);
                    break;
                case "results":
                    handleResultsCommand(examService, scanner);
                    break;
                case "health":
                    handleHealthCommand(examService, scanner);
                    break;
                case "metrics":
                    System.out.println(examService.getMetrics());
                    break;
                case "reset":
                    examService.resetCircuitBreaker();
                    System.out.println("Circuit breaker reset");
                    break;
                case "load":
                    handleLoadTestCommand(examService);
                    break;
                case "exit":
                    examService.shutdown();
                    System.out.println("Goodbye!");
                    return;
                default:
                    System.out.println("Unknown command. Available: submit, results, health, metrics, reset, load, exit");
            }
        }
    }
    
    private static void handleSubmitCommand(ExamService service, Scanner scanner) {
        System.out.print("Student ID: ");
        String studentId = scanner.nextLine().trim();
        
        System.out.print("Exam ID: ");
        String examId = scanner.nextLine().trim();
        
        System.out.print("Answer: ");
        String answer = scanner.nextLine().trim();
        
        try {
            CompletableFuture<String> future = service.submitExamAnswer(studentId, examId, answer);
            String result = future.get(10, TimeUnit.SECONDS);
            System.out.println("Success: " + result);
        } catch (Exception e) {
            System.out.println("Error: " + e.getMessage());
        }
    }
    
    private static void handleResultsCommand(ExamService service, Scanner scanner) {
        System.out.print("Student ID: ");
        String studentId = scanner.nextLine().trim();
        
        System.out.print("Exam ID: ");
        String examId = scanner.nextLine().trim();
        
        try {
            CompletableFuture<String> future = service.getExamResults(studentId, examId);
            String result = future.get(10, TimeUnit.SECONDS);
            System.out.println("Success: " + result);
        } catch (Exception e) {
            System.out.println("Error: " + e.getMessage());
        }
    }
    
    private static void handleHealthCommand(ExamService service, Scanner scanner) {
        System.out.print("Set service healthy (true/false): ");
        String input = scanner.nextLine().trim().toLowerCase();
        boolean healthy = "true".equals(input);
        service.setServiceHealthy(healthy);
    }
    
    private static void handleLoadTestCommand(ExamService service) {
        System.out.println("Running load test with 20 concurrent calls...");
        
        ExecutorService executor = Executors.newFixedThreadPool(10);
        CompletableFuture<?>[] futures = new CompletableFuture[20];
        
        for (int i = 0; i < 20; i++) {
            final int callId = i;
            futures[i] = CompletableFuture.runAsync(() -> {
                try {
                    CompletableFuture<String> result = service.submitExamAnswer("STU" + callId, "EXAM001", "Answer " + callId);
                    String response = result.get(10, TimeUnit.SECONDS);
                    System.out.println("Call " + callId + " succeeded: " + response);
                } catch (Exception e) {
                    System.out.println("Call " + callId + " failed: " + e.getMessage());
                }
            }, executor);
        }
        
        try {
            CompletableFuture.allOf(futures).get(30, TimeUnit.SECONDS);
            System.out.println("Load test completed");
            System.out.println("Final metrics: " + service.getMetrics());
        } catch (Exception e) {
            System.out.println("Load test error: " + e.getMessage());
        } finally {
            executor.shutdown();
        }
    }
}
