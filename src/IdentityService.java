package com.madrasati.reliability;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.*;
import java.util.logging.Logger;
import java.util.logging.Level;
import java.util.regex.Pattern;

/**
 * Identity Service for Madrasati Education Platform
 * Handles user authentication with retry logic, timeout handling, and security features
 */
public class IdentityService {
    private static final Logger logger = Logger.getLogger(IdentityService.class.getName());
    
    // Configuration constants
    private static final int MAX_LOGIN_ATTEMPTS = 3;
    private static final int LOCKOUT_DURATION_MINUTES = 15;
    private static final int SESSION_TIMEOUT_MINUTES = 30;
    private static final int CONNECTION_TIMEOUT_SECONDS = 10;
    private static final int MAX_RETRY_ATTEMPTS = 3;
    
    // Security patterns
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
        "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern STUDENT_ID_PATTERN = Pattern.compile("^[A-Za-z0-9]{6,12}$");
    
    // In-memory storage for demo (in production, use proper database)
    private final Map<String, UserAccount> userAccounts = new ConcurrentHashMap<>();
    private final Map<String, LoginAttempt> loginAttempts = new ConcurrentHashMap<>();
    private final Map<String, UserSession> activeSessions = new ConcurrentHashMap<>();
    private final ExecutorService executorService = Executors.newFixedThreadPool(10);
    
    // Metrics
    private int totalLoginAttempts = 0;
    private int successfulLogins = 0;
    private int failedLogins = 0;
    private int lockedAccounts = 0;
    
    public IdentityService() {
        // Initialize with some demo users
        initializeDemoUsers();
        
        // Start session cleanup task
        startSessionCleanupTask();
    }
    
    /**
     * Authenticate user with comprehensive retry and timeout logic
     */
    public CompletableFuture<AuthenticationResult> authenticateUser(String identifier, String password, 
                                                                   String userType, String clientInfo) {
        totalLoginAttempts++;
        
        return CompletableFuture.supplyAsync(() -> {
            try {
                // Input validation
                ValidationResult validation = validateLoginInput(identifier, password, userType);
                if (!validation.isValid()) {
                    failedLogins++;
                    return new AuthenticationResult(false, validation.getErrorMessage(), null, null);
                }
                
                // Check account lockout
                if (isAccountLocked(identifier)) {
                    failedLogins++;
                    return new AuthenticationResult(false, "Account is temporarily locked due to multiple failed attempts", null, null);
                }
                
                // Perform authentication with retry logic
                return performAuthenticationWithRetry(identifier, password, userType, clientInfo);
                
            } catch (Exception e) {
                failedLogins++;
                logger.log(Level.SEVERE, "Unexpected error during authentication", e);
                return new AuthenticationResult(false, "Authentication service temporarily unavailable", null, null);
            }
        }, executorService)
        .orTimeout(CONNECTION_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .exceptionally(throwable -> {
            failedLogins++;
            logger.log(Level.WARNING, "Authentication timeout or error", throwable);
            return new AuthenticationResult(false, "Authentication timeout. Please try again.", null, null);
        });
    }
    
    /**
     * Validate login input parameters
     */
    private ValidationResult validateLoginInput(String identifier, String password, String userType) {
        if (identifier == null || identifier.trim().isEmpty()) {
            return new ValidationResult(false, "Username/Email is required");
        }
        
        if (password == null || password.trim().isEmpty()) {
            return new ValidationResult(false, "Password is required");
        }
        
        if (password.length() < 6) {
            return new ValidationResult(false, "Password must be at least 6 characters");
        }
        
        if (userType == null || (!userType.equals("student") && !userType.equals("teacher") && !userType.equals("admin"))) {
            return new ValidationResult(false, "Invalid user type");
        }
        
        // Validate identifier format based on user type
        if (userType.equals("student")) {
            if (!STUDENT_ID_PATTERN.matcher(identifier).matches()) {
                return new ValidationResult(false, "Invalid student ID format");
            }
        } else {
            if (!EMAIL_PATTERN.matcher(identifier).matches()) {
                return new ValidationResult(false, "Invalid email format");
            }
        }
        
        return new ValidationResult(true, "Input validation successful");
    }
    
    /**
     * Check if account is locked due to failed attempts
     */
    private boolean isAccountLocked(String identifier) {
        LoginAttempt attempt = loginAttempts.get(identifier);
        if (attempt == null) {
            return false;
        }
        
        if (attempt.getFailedAttempts() >= MAX_LOGIN_ATTEMPTS) {
            LocalDateTime lockoutExpiry = attempt.getLastAttempt().plus(LOCKOUT_DURATION_MINUTES, ChronoUnit.MINUTES);
            if (LocalDateTime.now().isBefore(lockoutExpiry)) {
                return true;
            } else {
                // Lockout expired, reset attempts
                loginAttempts.remove(identifier);
                return false;
            }
        }
        
        return false;
    }
    
    /**
     * Perform authentication with retry logic
     */
    private AuthenticationResult performAuthenticationWithRetry(String identifier, String password, 
                                                               String userType, String clientInfo) {
        Exception lastException = null;
        
        for (int attempt = 1; attempt <= MAX_RETRY_ATTEMPTS; attempt++) {
            try {
                logger.info(String.format("Authentication attempt %d for user %s", attempt, identifier));
                
                // Simulate network delay and potential failures
                if (attempt > 1) {
                    Thread.sleep(500 * attempt); // Exponential backoff
                }
                
                // Perform actual authentication
                AuthenticationResult result = performAuthentication(identifier, password, userType, clientInfo);
                
                if (result.isSuccess()) {
                    // Reset failed attempts on successful login
                    loginAttempts.remove(identifier);
                    successfulLogins++;
                    logger.info(String.format("Authentication successful for user %s", identifier));
                } else {
                    // Record failed attempt
                    recordFailedAttempt(identifier);
                    failedLogins++;
                }
                
                return result;
                
            } catch (Exception e) {
                lastException = e;
                logger.log(Level.WARNING, String.format("Authentication attempt %d failed for user %s", attempt, identifier), e);
                
                if (attempt < MAX_RETRY_ATTEMPTS) {
                    try {
                        Thread.sleep(1000 * attempt); // Wait before retry
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        }
        
        recordFailedAttempt(identifier);
        failedLogins++;
        return new AuthenticationResult(false, "Authentication failed after " + MAX_RETRY_ATTEMPTS + 
                                      " attempts: " + (lastException != null ? lastException.getMessage() : "Unknown error"), 
                                      null, null);
    }
    
    /**
     * Core authentication logic
     */
    private AuthenticationResult performAuthentication(String identifier, String password, 
                                                      String userType, String clientInfo) throws Exception {
        // Simulate potential network/database issues
        if (Math.random() < 0.1) { // 10% chance of simulated failure
            throw new RuntimeException("Database connection timeout");
        }
        
        UserAccount account = userAccounts.get(identifier);
        if (account == null) {
            return new AuthenticationResult(false, "Invalid credentials", null, null);
        }
        
        if (!account.getUserType().equals(userType)) {
            return new AuthenticationResult(false, "Invalid user type for this account", null, null);
        }
        
        if (!verifyPassword(password, account.getPasswordHash(), account.getSalt())) {
            return new AuthenticationResult(false, "Invalid credentials", null, null);
        }
        
        if (!account.isActive()) {
            return new AuthenticationResult(false, "Account is deactivated", null, null);
        }
        
        // Create user session
        UserSession session = createUserSession(account, clientInfo);
        activeSessions.put(session.getSessionId(), session);
        
        return new AuthenticationResult(true, "Authentication successful", account, session);
    }
    
    /**
     * Record failed login attempt
     */
    private void recordFailedAttempt(String identifier) {
        LoginAttempt attempt = loginAttempts.computeIfAbsent(identifier, k -> new LoginAttempt());
        attempt.incrementFailedAttempts();
        attempt.setLastAttempt(LocalDateTime.now());
        
        if (attempt.getFailedAttempts() >= MAX_LOGIN_ATTEMPTS) {
            lockedAccounts++;
            logger.warning(String.format("Account locked for user %s due to %d failed attempts", 
                          identifier, attempt.getFailedAttempts()));
        }
    }
    
    /**
     * Create user session with security tokens
     */
    private UserSession createUserSession(UserAccount account, String clientInfo) {
        String sessionId = generateSecureToken();
        String accessToken = generateSecureToken();
        LocalDateTime expiryTime = LocalDateTime.now().plus(SESSION_TIMEOUT_MINUTES, ChronoUnit.MINUTES);
        
        return new UserSession(sessionId, account.getIdentifier(), account.getUserType(), 
                             accessToken, expiryTime, clientInfo);
    }
    
    /**
     * Validate user session
     */
    public CompletableFuture<SessionValidationResult> validateSession(String sessionId, String accessToken) {
        return CompletableFuture.supplyAsync(() -> {
            UserSession session = activeSessions.get(sessionId);
            if (session == null) {
                return new SessionValidationResult(false, "Session not found", null);
            }
            
            if (!session.getAccessToken().equals(accessToken)) {
                return new SessionValidationResult(false, "Invalid access token", null);
            }
            
            if (LocalDateTime.now().isAfter(session.getExpiryTime())) {
                activeSessions.remove(sessionId);
                return new SessionValidationResult(false, "Session expired", null);
            }
            
            // Extend session
            session.setExpiryTime(LocalDateTime.now().plus(SESSION_TIMEOUT_MINUTES, ChronoUnit.MINUTES));
            
            return new SessionValidationResult(true, "Session valid", session);
        }, executorService);
    }
    
    /**
     * Logout user and invalidate session
     */
    public CompletableFuture<Boolean> logout(String sessionId) {
        return CompletableFuture.supplyAsync(() -> {
            UserSession session = activeSessions.remove(sessionId);
            if (session != null) {
                logger.info(String.format("User %s logged out", session.getUserIdentifier()));
                return true;
            }
            return false;
        }, executorService);
    }
    
    /**
     * Get service metrics
     */
    public AuthenticationMetrics getMetrics() {
        double successRate = totalLoginAttempts > 0 ? 
            (double) successfulLogins / totalLoginAttempts * 100 : 0;
        
        return new AuthenticationMetrics(totalLoginAttempts, successfulLogins, failedLogins, 
                                       lockedAccounts, activeSessions.size(), successRate);
    }
    
    // Utility methods
    private void initializeDemoUsers() {
        // Create demo student
        String studentSalt = generateSalt();
        String studentHash = hashPassword("student123", studentSalt);
        userAccounts.put("STU001", new UserAccount("STU001", "student", studentHash, studentSalt, 
                        "Ahmed Ali", "ahmed.ali@student.madrasati.edu", true));
        
        // Create demo teacher
        String teacherSalt = generateSalt();
        String teacherHash = hashPassword("teacher123", teacherSalt);
        userAccounts.put("teacher@madrasati.edu", new UserAccount("teacher@madrasati.edu", "teacher", 
                        teacherHash, teacherSalt, "Dr. Fatima Hassan", "teacher@madrasati.edu", true));
        
        // Create demo admin
        String adminSalt = generateSalt();
        String adminHash = hashPassword("admin123", adminSalt);
        userAccounts.put("admin@madrasati.edu", new UserAccount("admin@madrasati.edu", "admin", 
                        adminHash, adminSalt, "System Administrator", "admin@madrasati.edu", true));
    }
    
    private String generateSalt() {
        SecureRandom random = new SecureRandom();
        byte[] salt = new byte[16];
        random.nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt);
    }
    
    private String hashPassword(String password, String salt) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(Base64.getDecoder().decode(salt));
            byte[] hashedPassword = md.digest(password.getBytes());
            return Base64.getEncoder().encodeToString(hashedPassword);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 algorithm not available", e);
        }
    }
    
    private boolean verifyPassword(String password, String hash, String salt) {
        return hashPassword(password, salt).equals(hash);
    }
    
    private String generateSecureToken() {
        SecureRandom random = new SecureRandom();
        byte[] token = new byte[32];
        random.nextBytes(token);
        return Base64.getEncoder().encodeToString(token);
    }
    
    private void startSessionCleanupTask() {
        ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);
        scheduler.scheduleAtFixedRate(() -> {
            LocalDateTime now = LocalDateTime.now();
            activeSessions.entrySet().removeIf(entry -> now.isAfter(entry.getValue().getExpiryTime()));
        }, 5, 5, TimeUnit.MINUTES);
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
    
    public static class UserAccount {
        private final String identifier;
        private final String userType;
        private final String passwordHash;
        private final String salt;
        private final String fullName;
        private final String email;
        private final boolean active;
        
        public UserAccount(String identifier, String userType, String passwordHash, String salt,
                          String fullName, String email, boolean active) {
            this.identifier = identifier;
            this.userType = userType;
            this.passwordHash = passwordHash;
            this.salt = salt;
            this.fullName = fullName;
            this.email = email;
            this.active = active;
        }
        
        // Getters
        public String getIdentifier() { return identifier; }
        public String getUserType() { return userType; }
        public String getPasswordHash() { return passwordHash; }
        public String getSalt() { return salt; }
        public String getFullName() { return fullName; }
        public String getEmail() { return email; }
        public boolean isActive() { return active; }
    }
    
    public static class LoginAttempt {
        private int failedAttempts = 0;
        private LocalDateTime lastAttempt;
        
        public void incrementFailedAttempts() { failedAttempts++; }
        public int getFailedAttempts() { return failedAttempts; }
        public LocalDateTime getLastAttempt() { return lastAttempt; }
        public void setLastAttempt(LocalDateTime lastAttempt) { this.lastAttempt = lastAttempt; }
    }
    
    public static class UserSession {
        private final String sessionId;
        private final String userIdentifier;
        private final String userType;
        private final String accessToken;
        private LocalDateTime expiryTime;
        private final String clientInfo;
        private final LocalDateTime createdAt;
        
        public UserSession(String sessionId, String userIdentifier, String userType, 
                          String accessToken, LocalDateTime expiryTime, String clientInfo) {
            this.sessionId = sessionId;
            this.userIdentifier = userIdentifier;
            this.userType = userType;
            this.accessToken = accessToken;
            this.expiryTime = expiryTime;
            this.clientInfo = clientInfo;
            this.createdAt = LocalDateTime.now();
        }
        
        // Getters and setters
        public String getSessionId() { return sessionId; }
        public String getUserIdentifier() { return userIdentifier; }
        public String getUserType() { return userType; }
        public String getAccessToken() { return accessToken; }
        public LocalDateTime getExpiryTime() { return expiryTime; }
        public void setExpiryTime(LocalDateTime expiryTime) { this.expiryTime = expiryTime; }
        public String getClientInfo() { return clientInfo; }
        public LocalDateTime getCreatedAt() { return createdAt; }
    }
    
    public static class AuthenticationResult {
        private final boolean success;
        private final String message;
        private final UserAccount userAccount;
        private final UserSession session;
        
        public AuthenticationResult(boolean success, String message, UserAccount userAccount, UserSession session) {
            this.success = success;
            this.message = message;
            this.userAccount = userAccount;
            this.session = session;
        }
        
        public boolean isSuccess() { return success; }
        public String getMessage() { return message; }
        public UserAccount getUserAccount() { return userAccount; }
        public UserSession getSession() { return session; }
        
        @Override
        public String toString() {
            return String.format("AuthenticationResult{success=%s, message='%s', user=%s}", 
                               success, message, userAccount != null ? userAccount.getFullName() : "null");
        }
    }
    
    public static class SessionValidationResult {
        private final boolean valid;
        private final String message;
        private final UserSession session;
        
        public SessionValidationResult(boolean valid, String message, UserSession session) {
            this.valid = valid;
            this.message = message;
            this.session = session;
        }
        
        public boolean isValid() { return valid; }
        public String getMessage() { return message; }
        public UserSession getSession() { return session; }
    }
    
    public static class AuthenticationMetrics {
        private final int totalAttempts;
        private final int successfulLogins;
        private final int failedLogins;
        private final int lockedAccounts;
        private final int activeSessions;
        private final double successRate;
        
        public AuthenticationMetrics(int total, int successful, int failed, int locked, int active, double rate) {
            this.totalAttempts = total;
            this.successfulLogins = successful;
            this.failedLogins = failed;
            this.lockedAccounts = locked;
            this.activeSessions = active;
            this.successRate = rate;
        }
        
        @Override
        public String toString() {
            return String.format("AuthMetrics{total=%d, successful=%d, failed=%d, locked=%d, active=%d, rate=%.2f%%}", 
                               totalAttempts, successfulLogins, failedLogins, lockedAccounts, activeSessions, successRate);
        }
    }
    
    // CLI interface for testing
    public static void main(String[] args) {
        IdentityService service = new IdentityService();
        Scanner scanner = new Scanner(System.in);
        
        System.out.println("=== Madrasati Identity Service ===");
        System.out.println("Demo accounts:");
        System.out.println("Student: STU001 / student123");
        System.out.println("Teacher: teacher@madrasati.edu / teacher123");
        System.out.println("Admin: admin@madrasati.edu / admin123");
        System.out.println("\nCommands: login, validate, logout, metrics, exit");
        
        String currentSessionId = null;
        String currentAccessToken = null;
        
        while (true) {
            System.out.print("\n> ");
            String command = scanner.nextLine().trim().toLowerCase();
            
            switch (command) {
                case "login":
                    AuthenticationResult result = handleLoginCommand(service, scanner);
                    if (result.isSuccess()) {
                        currentSessionId = result.getSession().getSessionId();
                        currentAccessToken = result.getSession().getAccessToken();
                    }
                    break;
                case "validate":
                    if (currentSessionId != null) {
                        handleValidateCommand(service, currentSessionId, currentAccessToken);
                    } else {
                        System.out.println("No active session. Please login first.");
                    }
                    break;
                case "logout":
                    if (currentSessionId != null) {
                        handleLogoutCommand(service, currentSessionId);
                        currentSessionId = null;
                        currentAccessToken = null;
                    } else {
                        System.out.println("No active session.");
                    }
                    break;
                case "metrics":
                    System.out.println(service.getMetrics());
                    break;
                case "exit":
                    service.executorService.shutdown();
                    System.out.println("Goodbye!");
                    return;
                default:
                    System.out.println("Unknown command. Available: login, validate, logout, metrics, exit");
            }
        }
    }
    
    private static AuthenticationResult handleLoginCommand(IdentityService service, Scanner scanner) {
        try {
            System.out.print("Username/Email: ");
            String identifier = scanner.nextLine().trim();
            
            System.out.print("Password: ");
            String password = scanner.nextLine().trim();
            
            System.out.print("User type (student/teacher/admin): ");
            String userType = scanner.nextLine().trim();
            
            CompletableFuture<AuthenticationResult> future = service.authenticateUser(identifier, password, userType, "CLI-Client");
            AuthenticationResult result = future.get();
            
            System.out.println("Result: " + result);
            return result;
            
        } catch (Exception e) {
            System.out.println("Error: " + e.getMessage());
            return new AuthenticationResult(false, e.getMessage(), null, null);
        }
    }
    
    private static void handleValidateCommand(IdentityService service, String sessionId, String accessToken) {
        try {
            CompletableFuture<SessionValidationResult> future = service.validateSession(sessionId, accessToken);
            SessionValidationResult result = future.get();
            
            System.out.println("Session validation: " + result.getMessage());
            if (result.isValid()) {
                System.out.println("Session expires at: " + result.getSession().getExpiryTime());
            }
            
        } catch (Exception e) {
            System.out.println("Error: " + e.getMessage());
        }
    }
    
    private static void handleLogoutCommand(IdentityService service, String sessionId) {
        try {
            CompletableFuture<Boolean> future = service.logout(sessionId);
            boolean success = future.get();
            
            System.out.println(success ? "Logout successful" : "Logout failed");
            
        } catch (Exception e) {
            System.out.println("Error: " + e.getMessage());
        }
    }
}
