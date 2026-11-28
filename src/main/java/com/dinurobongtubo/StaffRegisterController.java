package com.dinurobongtubo;

import java.io.IOException;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Base64;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.ComboBox;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

public class StaffRegisterController {

    private static final String STAFF_ACCESS_CODE = "HIRAM-STAFF-2026";
    private static final int HASH_ITERATIONS = 120000;

    @FXML private TextField fullNameField;
    @FXML private TextField staffIdField;
    @FXML private TextField contactNumberField;
    @FXML private ComboBox<String> departmentComboBox;
    @FXML private ComboBox<String> positionComboBox;
    @FXML private PasswordField passwordField;
    @FXML private PasswordField confirmPasswordField;
    @FXML private PasswordField accessCodeField;

    @FXML
    public void initialize() {
        departmentComboBox.getItems().addAll(
            "Property Custodian Office",
            "Laboratory Management",
            "IT & Media Services",
            "Engineering Workshop",
            "Athletics & Sports Office"
        );

        positionComboBox.getItems().addAll(
            "Property Custodian",
            "Lab Technician",
            "Equipment Officer",
            "Student Assistant (Authorized)"
        );
    }

    @FXML
    private void createStaffAccount() {
        String fullName = fullNameField.getText().trim();
        String staffId = staffIdField.getText().trim();
        String contact = contactNumberField.getText().trim();
        String department = departmentComboBox.getValue();
        String position = positionComboBox.getValue();
        String password = passwordField.getText();
        String confirmPassword = confirmPasswordField.getText();
        String accessCode = accessCodeField.getText().trim();

        if (fullName.isEmpty() || staffId.isEmpty() || contact.isEmpty()
                || department == null || position == null
                || password.isEmpty() || confirmPassword.isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "Missing Information",
                    "Please fill in all required staff details.");
            return;
        }

        if (!STAFF_ACCESS_CODE.equals(accessCode)) {
            showAlert(Alert.AlertType.ERROR, "Unauthorized Access",
                    "Invalid Staff Authorization Code. Contact the Property Custodian Office.");
            return;
        }

        if (password.length() < 6) {
            showAlert(Alert.AlertType.WARNING, "Weak Password",
                    "Password must be at least 6 characters long.");
            return;
        }

        if (!password.equals(confirmPassword)) {
            showAlert(Alert.AlertType.WARNING, "Password Mismatch",
                    "Password and Confirm Password do not match.");
            return;
        }

        String checkSql = "SELECT COUNT(*) FROM users WHERE student_id = ?";
        String insertSql =
            "INSERT INTO users (full_name, student_id, contact_number, department, block, account_type, password_hash, user_role) " +
            "VALUES (?, ?, ?, ?, ?, 'Staff', ?, 'Staff')";

        try (Connection connection = DatabaseConnection.getConnection()) {

            try (PreparedStatement checkStmt = connection.prepareStatement(checkSql)) {
                checkStmt.setString(1, staffId);
                try (ResultSet rs = checkStmt.executeQuery()) {
                    if (rs.next() && rs.getInt(1) > 0) {
                        showAlert(Alert.AlertType.WARNING, "ID Already Registered",
                                "Staff ID " + staffId + " already exists in the system.");
                        return;
                    }
                }
            }

            String hashedPassword = hashPassword(password);

            try (PreparedStatement insertStmt = connection.prepareStatement(insertSql)) {
                insertStmt.setString(1, fullName);
                insertStmt.setString(2, staffId);
                insertStmt.setString(3, contact);
                insertStmt.setString(4, department);
                insertStmt.setString(5, position);
                insertStmt.setString(6, hashedPassword);

                int rows = insertStmt.executeUpdate();
                if (rows > 0) {
                    showAlert(Alert.AlertType.INFORMATION, "Staff Account Created",
                            "Welcome, " + fullName + "!\nYour staff account (" + staffId + ") is ready.");
                    App.setRoot("secondary");
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Database Error",
                    "Unable to create staff account.\n\n" + e.getMessage());
        } catch (Exception e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Error",
                    "Unable to complete registration:\n\n" + e.getMessage());
        }
    }

    private String hashPassword(String password)
            throws NoSuchAlgorithmException, InvalidKeySpecException {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);

        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, HASH_ITERATIONS, 256);
        SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
        byte[] hash = factory.generateSecret(spec).getEncoded();

        String saltBase64 = Base64.getEncoder().encodeToString(salt);
        String hashBase64 = Base64.getEncoder().encodeToString(hash);
        return HASH_ITERATIONS + ":" + saltBase64 + ":" + hashBase64;
    }

    @FXML
    private void switchToLogin() throws IOException {
        App.setRoot("secondary");
    }

    @FXML
    private void switchToStudentRegister() throws IOException {
        App.setRoot("primary");
    }

    private void showAlert(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}