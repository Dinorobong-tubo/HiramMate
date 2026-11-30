package com.dinurobongtubo;

import java.io.IOException;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Base64;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Popup;
import javafx.stage.Window;
import javafx.util.Duration;

public class SecondaryController {

    @FXML
    private TextField studentIdField;

    @FXML
    private PasswordField passwordField;

    private Popup activeToastPopup;

    // LOGIN
    @FXML
    private void login() throws IOException {

        String studentId = studentIdField.getText().trim();
        String password = passwordField.getText();

        // CHECK EMPTY FIELDS
        if (studentId.isEmpty() && password.isEmpty()) {

            showToast(
                Alert.AlertType.WARNING,
                "Missing Information",
                "Please enter your ID and password."
            );

            return;
        }

        if (studentId.isEmpty()) {

            showToast(
                Alert.AlertType.WARNING,
                "Missing Student ID",
                "Please enter your Student ID."
            );

            return;
        }

        if (password.isEmpty()) {

            showToast(
                Alert.AlertType.WARNING,
                "Missing Password",
                "Please enter your password."
            );

            return;
        }

        String sql =
            "SELECT full_name, student_id, department, block, " +
            "password_hash, user_role " +
            "FROM users WHERE student_id = ?";

        try (
            Connection connection = DatabaseConnection.getConnection();
            PreparedStatement statement = connection.prepareStatement(sql)
        ) {

            statement.setString(1, studentId);

            try (ResultSet result = statement.executeQuery()) {

                if (result.next()) {

                    String storedHash = result.getString("password_hash");

                    if (verifyPassword(password, storedHash)) {

                        String fullName = result.getString("full_name");
                        String actualStudentId = result.getString("student_id");
                        String department = result.getString("department");
                        String block = result.getString("block");
                        String userRole = result.getString("user_role");

                        // KEEP STUDENT SESSION INFORMATION
                        StudentSession.fullName = fullName;
                        StudentSession.studentId = actualStudentId;
                        StudentSession.department = department;
                        StudentSession.block = block;

                        // CHECK USER ROLE
                        if (userRole == null) {

                            showToast(
                                Alert.AlertType.WARNING,
                                "Account Error",
                                "Your account has no assigned role. Please contact the administrator."
                            );

                            return;
                        }

                        // ROUTE BASED ON USER ROLE
                        switch (userRole.trim().toLowerCase()) {

                            case "student":

                                App.setRoot("student-dashboard");
                                break;

                            case "staff":

                                StaffSession.fullName = fullName;
                                StaffSession.studentId = actualStudentId;

                                App.setRoot("staff-dashboard");
                                break;

                            case "admin":

                                showToast(
                                    Alert.AlertType.INFORMATION,
                                    "Admin Dashboard",
                                    "Admin Dashboard is not available yet."
                                );

                                break;

                            default:

                                showToast(
                                    Alert.AlertType.WARNING,
                                    "Unrecognized Role",
                                    "Unrecognized account role: " + userRole
                                );

                                break;
                        }

                    } else {

                        showToast(
                            Alert.AlertType.ERROR,
                            "Login Failed",
                            "Incorrect Student ID or password."
                        );
                    }

                } else {

                    showToast(
                        Alert.AlertType.ERROR,
                        "Login Failed",
                        "Incorrect Student ID or password."
                    );
                }
            }

        } catch (Exception e) {

            e.printStackTrace();

            showToast(
                Alert.AlertType.ERROR,
                "Login Error",
                "Unable to log in. Please check your database connection."
            );
        }
    }

    // VERIFY PASSWORD
    private boolean verifyPassword(
        String password,
        String storedHash
    ) throws Exception {

        String[] parts = storedHash.split(":");

        int iterations = Integer.parseInt(parts[0]);

        byte[] salt = Base64.getDecoder().decode(parts[1]);

        byte[] expectedHash = Base64.getDecoder().decode(parts[2]);

        PBEKeySpec spec = new PBEKeySpec(
            password.toCharArray(),
            salt,
            iterations,
            256
        );

        SecretKeyFactory factory =
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");

        byte[] actualHash = factory.generateSecret(spec).getEncoded();

        spec.clearPassword();

        return MessageDigest.isEqual(expectedHash, actualHash);
    }

    // SMALL TOP NOTIFICATION
    private void showToast(
        Alert.AlertType type,
        String title,
        String message
    ) {

        if (studentIdField.getScene() == null) {
            return;
        }

        Window window = studentIdField.getScene().getWindow();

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

    // SWITCH TO STUDENT REGISTRATION
    @FXML
    private void switchToPrimary() throws IOException {

        App.setRoot("primary");
    }

    // SWITCH TO STAFF REGISTRATION
    @FXML
    private void switchToStaffRegister() throws IOException {

        App.setRoot("staff-register");
    }
}
