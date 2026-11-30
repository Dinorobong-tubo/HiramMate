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

import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Popup;
import javafx.stage.Window;
import javafx.util.Duration;

public class StaffRegisterController {

    private static final String STAFF_ACCESS_CODE = "HIRAM-STAFF-2026";
    private static final int HASH_ITERATIONS = 120000;

    @FXML
    private TextField fullNameField;

    @FXML
    private TextField staffIdField;

    @FXML
    private TextField contactNumberField;

    @FXML
    private ComboBox<String> departmentComboBox;

    @FXML
    private ComboBox<String> positionComboBox;

    @FXML
    private PasswordField passwordField;

    @FXML
    private PasswordField confirmPasswordField;

    @FXML
    private PasswordField accessCodeField;

    private Popup activeToastPopup;

    // INITIALIZE FORM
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

    // CREATE STAFF ACCOUNT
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

        // CHECK EMPTY FIELDS
        if (fullName.isEmpty() ||
            staffId.isEmpty() ||
            contact.isEmpty() ||
            department == null ||
            position == null ||
            password.isEmpty() ||
            confirmPassword.isEmpty() ||
            accessCode.isEmpty()) {

            showToast(
                Alert.AlertType.WARNING,
                "Missing Information",
                "Please fill in all required staff details."
            );

            return;
        }

        // CHECK AUTHORIZATION CODE
        if (!STAFF_ACCESS_CODE.equals(accessCode)) {

            showToast(
                Alert.AlertType.ERROR,
                "Unauthorized Access",
                "Invalid Staff Authorization Code. Contact the Property Custodian Office."
            );

            return;
        }

        // CHECK PASSWORD LENGTH
        if (password.length() < 6) {

            showToast(
                Alert.AlertType.WARNING,
                "Weak Password",
                "Password must be at least 6 characters long."
            );

            return;
        }

        // CHECK PASSWORD MATCH
        if (!password.equals(confirmPassword)) {

            showToast(
                Alert.AlertType.WARNING,
                "Password Mismatch",
                "Password and Confirm Password do not match."
            );

            return;
        }

        String checkSql =
            "SELECT COUNT(*) FROM users WHERE student_id = ?";

        String insertSql =
            "INSERT INTO users " +
            "(full_name, student_id, contact_number, department, block, account_type, password_hash, user_role) " +
            "VALUES (?, ?, ?, ?, ?, 'Staff', ?, 'Staff')";

        try (Connection connection = DatabaseConnection.getConnection()) {

            // CHECK EXISTING STAFF ID
            try (PreparedStatement checkStmt =
                connection.prepareStatement(checkSql)) {

                checkStmt.setString(1, staffId);

                try (ResultSet rs = checkStmt.executeQuery()) {

                    if (rs.next() && rs.getInt(1) > 0) {

                        showToast(
                            Alert.AlertType.WARNING,
                            "ID Already Registered",
                            "Staff ID " + staffId + " already exists in the system."
                        );

                        return;
                    }
                }
            }

            // HASH PASSWORD
            String hashedPassword = hashPassword(password);

            // INSERT STAFF ACCOUNT
            try (PreparedStatement insertStmt =
                connection.prepareStatement(insertSql)) {

                insertStmt.setString(1, fullName);
                insertStmt.setString(2, staffId);
                insertStmt.setString(3, contact);
                insertStmt.setString(4, department);
                insertStmt.setString(5, position);
                insertStmt.setString(6, hashedPassword);

                int rows = insertStmt.executeUpdate();

                if (rows > 0) {

                    showToast(
                        Alert.AlertType.INFORMATION,
                        "Staff Account Created",
                        "Welcome, " + fullName +
                        "! Your staff account is ready."
                    );

                    // NAVIGATE AFTER NOTIFICATION
                    PauseTransition delay = new PauseTransition(
                        Duration.seconds(2)
                    );

                    delay.setOnFinished(event -> {

                        try {
                            App.setRoot("secondary");

                        } catch (IOException e) {
                            e.printStackTrace();
                        }
                    });

                    delay.play();
                }
            }

        } catch (SQLException e) {

            e.printStackTrace();

            showToast(
                Alert.AlertType.ERROR,
                "Database Error",
                "Unable to create staff account. Please try again."
            );

        } catch (Exception e) {

            e.printStackTrace();

            showToast(
                Alert.AlertType.ERROR,
                "Registration Error",
                "Unable to complete registration. Please try again."
            );
        }
    }

    // PASSWORD HASHING
    private String hashPassword(String password)
        throws NoSuchAlgorithmException, InvalidKeySpecException {

        byte[] salt = new byte[16];

        new SecureRandom().nextBytes(salt);

        PBEKeySpec spec = new PBEKeySpec(
            password.toCharArray(),
            salt,
            HASH_ITERATIONS,
            256
        );

        SecretKeyFactory factory =
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");

        byte[] hash = factory.generateSecret(spec).getEncoded();

        String saltBase64 =
            Base64.getEncoder().encodeToString(salt);

        String hashBase64 =
            Base64.getEncoder().encodeToString(hash);

        return HASH_ITERATIONS + ":" +
            saltBase64 + ":" + hashBase64;
    }

    // SMALL TOP NOTIFICATION
    private void showToast(
        Alert.AlertType type,
        String title,
        String message
    ) {

        if (passwordField.getScene() == null) {
            return;
        }

        Window window = passwordField.getScene().getWindow();

        if (window == null || !window.isShowing()) {
            return;
        }

        // CLOSE PREVIOUS NOTIFICATION
        if (activeToastPopup != null) {
            activeToastPopup.hide();
        }

        String backgroundColor;
        String titleColor;

        switch (type) {

            case ERROR:
                backgroundColor = "#FCE8E8";
                titleColor = "#B42318";
                break;

            case WARNING:
                backgroundColor = "#FFF4DB";
                titleColor = "#A15C00";
                break;

            default:
                backgroundColor = "#E8F5E9";
                titleColor = "#237A3B";
                break;
        }

        Label titleLabel = new Label(title);

        titleLabel.setStyle(
            "-fx-font-size: 13px;" +
            "-fx-font-weight: bold;" +
            "-fx-text-fill: " + titleColor + ";"
        );

        Label messageLabel = new Label(message);

        messageLabel.setWrapText(true);

        messageLabel.setStyle(
            "-fx-font-size: 12px;" +
            "-fx-text-fill: #333333;"
        );

        VBox notification = new VBox(3, titleLabel, messageLabel);

        notification.setAlignment(Pos.CENTER_LEFT);
        notification.setPadding(new Insets(10, 16, 10, 16));
        notification.setPrefWidth(320);
        notification.setMaxWidth(320);
        notification.setMaxHeight(Region.USE_PREF_SIZE);

        notification.setStyle(
            "-fx-background-color: " + backgroundColor + ";" +
            "-fx-background-radius: 9;" +
            "-fx-border-radius: 9;" +
            "-fx-border-color: " + titleColor + ";" +
            "-fx-border-width: 1;" +
            "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.15), 10, 0, 0, 3);"
        );

        Popup popup = new Popup();

        popup.getContent().add(notification);
        popup.setAutoFix(true);
        popup.setAutoHide(false);

        activeToastPopup = popup;

        double x = window.getX() + (window.getWidth() - 320) / 2;
        double y = window.getY() + 15;

        popup.show(window, x, y);

        // FADE IN
        FadeTransition fadeIn = new FadeTransition(
            Duration.millis(180),
            notification
        );

        fadeIn.setFromValue(0);
        fadeIn.setToValue(1);
        fadeIn.play();

        // WAIT BEFORE DISAPPEARING
        PauseTransition delay = new PauseTransition(
            Duration.seconds(3)
        );

        delay.setOnFinished(event -> {

            FadeTransition fadeOut = new FadeTransition(
                Duration.millis(250),
                notification
            );

            fadeOut.setFromValue(1);
            fadeOut.setToValue(0);

            fadeOut.setOnFinished(e -> {

                popup.hide();

                if (activeToastPopup == popup) {
                    activeToastPopup = null;
                }
            });

            fadeOut.play();
        });

        delay.play();
    }

    // SWITCH TO LOGIN
    @FXML
    private void switchToLogin() throws IOException {

        App.setRoot("secondary");
    }

    // SWITCH TO STUDENT REGISTRATION
    @FXML
    private void switchToStudentRegister() throws IOException {

        App.setRoot("primary");
    }
}
