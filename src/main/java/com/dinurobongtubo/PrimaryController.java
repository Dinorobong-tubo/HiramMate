package com.dinurobongtubo;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.security.SecureRandom;
import java.security.spec.KeySpec;
import java.util.Base64;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Popup;
import javafx.stage.Window;
import javafx.util.Duration;

public class PrimaryController {

    @FXML
    private TextField fullNameField;

    @FXML
    private TextField studentIdField;

    @FXML
    private TextField contactNumberField;

    @FXML
    private ComboBox<String> departmentComboBox;

    @FXML
    private TextField blockTextField;

    @FXML
    private PasswordField passwordField;

    @FXML
    private PasswordField confirmPasswordField;

    @FXML
    private RadioButton borrowRadio;

    @FXML
    private RadioButton donateRadio;

    @FXML
    private HBox borrowOptionBox;

    @FXML
    private HBox donateOptionBox;

    @FXML
    private Button createAccountButton;

    @FXML
    private Hyperlink loginLink;

    private Popup activeToastPopup;

    // INITIALIZE THE FORM
    @FXML
    public void initialize() {

        departmentComboBox.getItems().addAll(
            "CICS - College of Informatics and Computing Sciences",
            "CAFAD - College of Architecture, Fine Arts and Design",
            "COE - College of Engineering",
            "CET - College of Engineering Technology"
        );

        // CREATE RADIO BUTTON GROUP
        ToggleGroup accountTypeGroup = new ToggleGroup();

        borrowRadio.setToggleGroup(accountTypeGroup);
        donateRadio.setToggleGroup(accountTypeGroup);

        // DEFAULT SELECTION
        borrowRadio.setSelected(true);

        // WATCH BORROW SELECTION
        borrowRadio.selectedProperty().addListener(
            (observable, oldValue, newValue) -> updateOptionStyles()
        );

        // WATCH DONATE SELECTION
        donateRadio.selectedProperty().addListener(
            (observable, oldValue, newValue) -> updateOptionStyles()
        );

        // MAKE BORROW CARD CLICKABLE
        borrowOptionBox.setOnMouseClicked(event -> {
            borrowRadio.setSelected(true);
        });

        // MAKE DONATE CARD CLICKABLE
        donateOptionBox.setOnMouseClicked(event -> {
            donateRadio.setSelected(true);
        });

        // APPLY INITIAL STYLE
        updateOptionStyles();
    }

    // UPDATE BORROW AND DONATE HIGHLIGHTS
    private void updateOptionStyles() {

        String selectedStyle =
            "-fx-background-color: #FBE9ED;" +
            "-fx-border-color: #AD2638;" +
            "-fx-border-width: 2;" +
            "-fx-border-radius: 15;" +
            "-fx-background-radius: 15;" +
            "-fx-padding: 12;";

        String unselectedStyle =
            "-fx-background-color: white;" +
            "-fx-border-color: #DDDDDD;" +
            "-fx-border-width: 2;" +
            "-fx-border-radius: 15;" +
            "-fx-background-radius: 15;" +
            "-fx-padding: 12;";

        if (borrowRadio.isSelected()) {

            borrowOptionBox.setStyle(selectedStyle);
            donateOptionBox.setStyle(unselectedStyle);

        } else {

            borrowOptionBox.setStyle(unselectedStyle);
            donateOptionBox.setStyle(selectedStyle);
        }
    }

    // CREATE ACCOUNT
    @FXML
    private void createAccount() {

        // GET FORM INFORMATION
        String fullName = fullNameField.getText().trim();
        String studentId = studentIdField.getText().trim();
        String contactNumber = contactNumberField.getText().trim();
        String department = departmentComboBox.getValue();
        String block = blockTextField.getText().trim();

        String password = passwordField.getText();
        String confirmPassword = confirmPasswordField.getText();

        String accountType = borrowRadio.isSelected()
            ? "Borrow"
            : "Donate";

        // CHECK EMPTY FIELDS
        if (fullName.isEmpty() ||
            studentId.isEmpty() ||
            contactNumber.isEmpty() ||
            department == null ||
            block.isEmpty() ||
            password.isEmpty() ||
            confirmPassword.isEmpty()) {

            showToast(
                Alert.AlertType.WARNING,
                "Incomplete Information",
                "Please fill in all fields."
            );

            return;
        }

        // CHECK PASSWORD MATCH
        if (!password.equals(confirmPassword)) {

            showToast(
                Alert.AlertType.WARNING,
                "Password Mismatch",
                "Your passwords do not match."
            );

            return;
        }

        // CHECK PASSWORD LENGTH
        if (password.length() < 8) {

            showToast(
                Alert.AlertType.WARNING,
                "Weak Password",
                "Your password must have at least 8 characters."
            );

            return;
        }

        // HASH PASSWORD
        String passwordHash;

        try {

            passwordHash = hashPassword(password);

        } catch (Exception e) {

            e.printStackTrace();

            showToast(
                Alert.AlertType.ERROR,
                "Password Error",
                "Unable to process your password."
            );

            return;
        }

        // SQL INSERT STATEMENT
        String sql =
            "INSERT INTO users " +
            "(full_name, student_id, contact_number, " +
            "department, block, account_type, password_hash) " +
            "VALUES (?, ?, ?, ?, ?, ?, ?)";

        // CONNECT AND SAVE TO DATABASE
        try (
            Connection connection = DatabaseConnection.getConnection();

            PreparedStatement statement =
                connection.prepareStatement(sql)
        ) {

            statement.setString(1, fullName);
            statement.setString(2, studentId);
            statement.setString(3, contactNumber);
            statement.setString(4, department);
            statement.setString(5, block);
            statement.setString(6, accountType);
            statement.setString(7, passwordHash);

            statement.executeUpdate();

            // SUCCESS NOTIFICATION
            showToast(
                Alert.AlertType.INFORMATION,
                "Registration Successful",
                "Your HiramMate account has been created!"
            );

            // CLEAR FORM
            clearFields();

        } catch (SQLException e) {

            e.printStackTrace();

            // CHECK DUPLICATE STUDENT ID
            if (e.getSQLState() != null &&
                e.getSQLState().startsWith("23")) {

                showToast(
                    Alert.AlertType.WARNING,
                    "Registration Failed",
                    "This Student ID is already registered."
                );

            } else {

                showToast(
                    Alert.AlertType.ERROR,
                    "Database Error",
                    "Unable to save your account. Please try again."
                );
            }
        }
    }

    // PASSWORD HASHING USING PBKDF2
    private String hashPassword(String password) throws Exception {

        int iterations = 120000;

        byte[] salt = new byte[16];

        new SecureRandom().nextBytes(salt);

        KeySpec spec = new PBEKeySpec(
            password.toCharArray(),
            salt,
            iterations,
            256
        );

        SecretKeyFactory factory =
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");

        byte[] hash = factory.generateSecret(spec).getEncoded();

        return iterations + ":" +
            Base64.getEncoder().encodeToString(salt) + ":" +
            Base64.getEncoder().encodeToString(hash);
    }

    // CLEAR FORM AFTER SUCCESSFUL REGISTRATION
    private void clearFields() {

        fullNameField.clear();
        studentIdField.clear();
        contactNumberField.clear();

        departmentComboBox.getSelectionModel().clearSelection();

        blockTextField.clear();

        passwordField.clear();
        confirmPasswordField.clear();

        borrowRadio.setSelected(true);
    }

    // SMALL TOP NOTIFICATION
    private void showToast(
        Alert.AlertType type,
        String title,
        String message
    ) {

        if (createAccountButton.getScene() == null) {
            return;
        }

        Window window = createAccountButton.getScene().getWindow();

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
    private void switchToSecondary() throws IOException {

        App.setRoot("secondary");
    }
}
