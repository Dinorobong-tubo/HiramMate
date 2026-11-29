
package com.dinurobongtubo;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

import javafx.animation.FadeTransition;
import javafx.animation.TranslateTransition;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.layout.GridPane;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextAlignment;
import javafx.util.Duration;

public class BorrowedReturnsController {

    @FXML private Label profileInitials;
    @FXML private Label profileName;
    @FXML private Label profileDetails;

    @FXML private GridPane borrowedItemsGrid;
    @FXML private ScrollPane mainScroll;

    // The complete overlay, not just the form.
    @FXML private StackPane extensionOverlay;

    @FXML private VBox extensionFormPanel;
    @FXML private Label extensionItemNameLabel;
    @FXML private Label currentDueDateLabel;
    @FXML private Label newDueDateLabel;
    @FXML private Label extensionFormMessage;
    @FXML private Label extensionPageFeedback;

    private int selectedRecordId = -1;
    private String selectedItemName;
    private LocalDate selectedCurrentDueDate;

    private final DateTimeFormatter dateFormatter =
        DateTimeFormatter.ofPattern("MMMM d, yyyy");

    @FXML
    public void initialize() {

        loadProfile();
        loadBorrowedItems();

        // Completely disable the overlay when the form is closed.
        extensionOverlay.setVisible(false);
        extensionOverlay.setManaged(false);
        extensionOverlay.setMouseTransparent(true);

        extensionFormPanel.setVisible(false);
        extensionFormPanel.setManaged(false);
        extensionFormPanel.setMouseTransparent(true);
        extensionFormPanel.setOpacity(1);
        extensionFormPanel.setTranslateY(0);

        extensionPageFeedback.setVisible(false);
        extensionPageFeedback.setManaged(false);
    }

    // ==========================================
    // PROFILE
    // ==========================================

    private void loadProfile() {

        String name = StudentSession.fullName;

        if (name == null || name.isBlank()) {
            name = "Student";
        }

        profileName.setText(name);

        String[] nameParts = name.trim().split("\\s+");
        StringBuilder initials = new StringBuilder();

        for (String part : nameParts) {
            if (!part.isEmpty()) {
                initials.append(part.charAt(0));
            }
        }

        String initialsText = initials.toString().toUpperCase();

        profileInitials.setText(
            initialsText.length() > 2
                ? initialsText.substring(0, 2)
                : initialsText
        );

        String studentId = StudentSession.studentId;

        profileDetails.setText(
            studentId != null ? studentId : "No Student ID"
        );
    }

    // ==========================================
    // LOAD BORROWED ITEMS
    // ==========================================

    private void loadBorrowedItems() {

        borrowedItemsGrid.getChildren().clear();

        String sql =
            "SELECT br.request_id, br.quantity, br.purpose, " +
            "br.pickup_date, br.due_date, br.status, " +
            "i.item_code, i.item_name, i.category, " +
            "r.record_id, r.borrow_date, " +
            "r.due_date AS record_due_date, " +
            "r.status AS record_status, " +
            "(SELECT er.status " +
            " FROM extension_requests er " +
            " WHERE er.record_id = r.record_id " +
            " ORDER BY er.request_date DESC, er.extension_id DESC " +
            " LIMIT 1) AS extension_status " +
            "FROM borrow_requests br " +
            "INNER JOIN users u ON br.user_id = u.user_id " +
            "INNER JOIN items i ON br.item_id = i.item_id " +
            "LEFT JOIN borrow_records r ON br.request_id = r.request_id " +
            "WHERE u.student_id = ? " +
            "AND (br.status IN ('Approved', 'Reserved') " +
            "OR r.status = 'Borrowed') " +
            "ORDER BY br.request_date DESC";

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement =
                 connection.prepareStatement(sql)) {

            statement.setString(1, StudentSession.studentId);

            try (ResultSet result = statement.executeQuery()) {

                int column = 0;
                int row = 0;
                int count = 0;

                while (result.next()) {

                    int requestId = result.getInt("request_id");
                    int recordId = result.getInt("record_id");

                    String itemCode = result.getString("item_code");
                    String itemName = result.getString("item_name");
                    String category = result.getString("category");
                    String purpose = result.getString("purpose");

                    int quantity = result.getInt("quantity");

                    String requestStatus = result.getString("status");
                    String recordStatus = result.getString("record_status");
                    String extensionStatus =
                        result.getString("extension_status");

                    java.sql.Date borrowDate =
                        result.getDate("borrow_date");

                    LocalDate pickupDate =
                        borrowDate != null
                            ? borrowDate.toLocalDate()
                            : getLocalDate(result, "pickup_date");

                    java.sql.Date recordDueDate =
                        result.getDate("record_due_date");

                    LocalDate dueDate =
                        recordDueDate != null
                            ? recordDueDate.toLocalDate()
                            : getLocalDate(result, "due_date");

                    String displayStatus =
                        recordStatus != null
                            ? recordStatus
                            : requestStatus;

                    VBox card = createBorrowedCard(
                        requestId,
                        recordId,
                        itemCode,
                        itemName,
                        category,
                        purpose,
                        quantity,
                        pickupDate,
                        dueDate,
                        displayStatus,
                        requestStatus,
                        recordStatus,
                        extensionStatus
                    );

                    borrowedItemsGrid.add(card, column, row);

                    column++;

                    if (column >= 2) {
                        column = 0;
                        row++;
                    }

                    count++;
                }

                if (count == 0) {
                    showEmptyMessage();
                }
            }

        } catch (SQLException e) {

            e.printStackTrace();

            showAlert(
                Alert.AlertType.ERROR,
                "Database Error",
                "Unable to load your borrowed items.\n\n" +
                e.getMessage()
            );
        }
    }

    // ==========================================
    // CREATE BORROWED ITEM CARD
    // ==========================================

    private VBox createBorrowedCard(
        int requestId,
        int recordId,
        String itemCode,
        String itemName,
        String category,
        String purpose,
        int quantity,
        LocalDate pickupDate,
        LocalDate dueDate,
        String displayStatus,
        String requestStatus,
        String recordStatus,
        String extensionStatus
    ) {

        VBox card = new VBox(15);
        card.getStyleClass().add("borrow-card");
        card.setPadding(new Insets(21));

        HBox header = new HBox();
        header.setAlignment(Pos.CENTER_LEFT);

        Label requestLabel = new Label(
            String.format("REQ-%04d", requestId)
        );

        requestLabel.getStyleClass().add("request-id");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label statusLabel = new Label(displayStatus);
        statusLabel.getStyleClass().add(getStatusStyle(displayStatus));

        header.getChildren().addAll(
            requestLabel,
            spacer,
            statusLabel
        );

        HBox itemRow = new HBox(12);
        itemRow.setAlignment(Pos.CENTER_LEFT);

        Label itemIcon = new Label("▣");
        itemIcon.setMinSize(46, 46);
        itemIcon.setAlignment(Pos.CENTER);

        itemIcon.setStyle(
            "-fx-background-color: #FCEBEC;" +
            "-fx-text-fill: #B93838;" +
            "-fx-font-size: 23px;" +
            "-fx-background-radius: 11px;"
        );

        VBox itemInformation = new VBox(5);
        HBox.setHgrow(itemInformation, Priority.ALWAYS);

        Label nameLabel = new Label(itemName);
        nameLabel.getStyleClass().add("item-title");
        nameLabel.setWrapText(true);

        Label descriptionLabel = new Label(
            (category == null ? "Uncategorized" : category) +
            " • " +
            (purpose == null || purpose.isBlank()
                ? "No borrowing purpose provided"
                : purpose)
        );

        descriptionLabel.getStyleClass().add("item-description");
        descriptionLabel.setWrapText(true);

        Label codeLabel = new Label(
            "Item Code: " + itemCode + " | Quantity: " + quantity
        );

        codeLabel.getStyleClass().add("date-label");

        itemInformation.getChildren().addAll(
            nameLabel,
            descriptionLabel,
            codeLabel
        );

        itemRow.getChildren().addAll(
            itemIcon,
            itemInformation
        );

        HBox dateSection = new HBox(25);
        dateSection.getStyleClass().add("date-section");

        VBox pickupBox = new VBox(6);
        HBox.setHgrow(pickupBox, Priority.ALWAYS);

        Label pickupTitle = new Label("PICKUP DATE");
        pickupTitle.getStyleClass().add("date-label");

        Label pickupValue = new Label(formatDate(pickupDate));
        pickupValue.getStyleClass().add("date-value");

        pickupBox.getChildren().addAll(
            pickupTitle,
            pickupValue
        );

        VBox dueBox = new VBox(6);
        HBox.setHgrow(dueBox, Priority.ALWAYS);

        Label dueTitle = new Label("RETURN DUE DATE");
        dueTitle.getStyleClass().add("date-label");

        Label dueValue = new Label(formatDate(dueDate));
        dueValue.getStyleClass().add("date-value");

        dueBox.getChildren().addAll(
            dueTitle,
            dueValue
        );

        dateSection.getChildren().addAll(
            pickupBox,
            dueBox
        );

        String extensionText =
            extensionStatus == null
                ? "Not requested"
                : extensionStatus;

        Label extensionStatusLabel = new Label(
            "Extension request: " + extensionText
        );

        extensionStatusLabel.getStyleClass().add(
            getExtensionStatusStyle(extensionStatus)
        );

        extensionStatusLabel.setMaxWidth(Double.MAX_VALUE);

        HBox buttons = new HBox(10);
        buttons.setAlignment(Pos.CENTER_LEFT);

        Button extensionButton =
            new Button("Request 2-day extension");

        extensionButton.getStyleClass().add("primary-button");
        extensionButton.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(extensionButton, Priority.ALWAYS);

        if (recordId > 0 &&
            "Borrowed".equalsIgnoreCase(recordStatus)) {

            if ("Pending".equalsIgnoreCase(extensionStatus)) {

                extensionButton.setText("Extension request pending");
                extensionButton.setDisable(true);

            } else if ("Approved".equalsIgnoreCase(extensionStatus)) {

                extensionButton.setText("Extension approved");
                extensionButton.setDisable(true);

            } else {

                if ("Rejected".equalsIgnoreCase(extensionStatus)) {
                    extensionButton.setText(
                        "Request another 2-day extension"
                    );
                }

                extensionButton.setOnAction(event ->
                    openExtensionRequestForm(
                        recordId,
                        itemName,
                        dueDate
                    )
                );
            }

        } else {

            extensionButton.setText("Extension unavailable");
            extensionButton.setDisable(true);
        }

        if ("Reserved".equalsIgnoreCase(requestStatus)) {

            Button cancelButton =
                new Button("Cancel reservation");

            cancelButton.getStyleClass().add("secondary-button");

            cancelButton.setOnAction(event ->
                cancelReservation(requestId)
            );

            buttons.getChildren().add(cancelButton);
        }

        buttons.getChildren().add(extensionButton);

        card.getChildren().addAll(
            header,
            itemRow,
            dateSection,
            extensionStatusLabel,
            buttons
        );

        return card;
    }

    // ==========================================
    // EXTENSION STATUS STYLE
    // ==========================================

    private String getExtensionStatusStyle(String status) {

        if (status == null) {
            return "extension-status-none";
        }

        switch (status.toLowerCase()) {

            case "pending":
                return "extension-status-pending";

            case "approved":
                return "extension-status-approved";

            case "rejected":
                return "extension-status-rejected";

            default:
                return "extension-status-none";
        }
    }

    // ==========================================
    // OPEN CENTERED EXTENSION FORM
    // ==========================================

    private void openExtensionRequestForm(
        int recordId,
        String itemName,
        LocalDate currentDueDate
    ) {

        selectedRecordId = recordId;
        selectedItemName = itemName;
        selectedCurrentDueDate = currentDueDate;

        extensionItemNameLabel.setText(
            itemName != null ? itemName : "Unknown item"
        );

        currentDueDateLabel.setText(
            formatDate(currentDueDate)
        );

        LocalDate proposedDueDate =
            currentDueDate != null
                ? currentDueDate.plusDays(2)
                : null;

        newDueDateLabel.setText(
            formatDate(proposedDueDate)
        );

        extensionFormMessage.setText("");
        extensionFormMessage.setVisible(false);
        extensionFormMessage.setManaged(false);

        extensionPageFeedback.setText("");
        extensionPageFeedback.setVisible(false);
        extensionPageFeedback.setManaged(false);

        // Activate the overlay only when opening the form.
        extensionOverlay.setManaged(true);
        extensionOverlay.setVisible(true);
        extensionOverlay.setMouseTransparent(false);

        extensionFormPanel.setManaged(true);
        extensionFormPanel.setVisible(true);
        extensionFormPanel.setMouseTransparent(false);

        extensionFormPanel.setOpacity(0);
        extensionFormPanel.setTranslateY(-15);

        FadeTransition fadeIn =
            new FadeTransition(
                Duration.millis(220),
                extensionFormPanel
            );

        fadeIn.setFromValue(0);
        fadeIn.setToValue(1);

        TranslateTransition slideIn =
            new TranslateTransition(
                Duration.millis(220),
                extensionFormPanel
            );

        slideIn.setFromY(-15);
        slideIn.setToY(0);

        fadeIn.play();
        slideIn.play();
    }

    // ==========================================
    // CLOSE EXTENSION FORM
    // ==========================================

    @FXML
    private void closeExtensionRequestForm() {

        if (!extensionOverlay.isVisible()) {
            return;
        }

        FadeTransition fadeOut =
            new FadeTransition(
                Duration.millis(160),
                extensionFormPanel
            );

        fadeOut.setFromValue(extensionFormPanel.getOpacity());
        fadeOut.setToValue(0);

        TranslateTransition slideOut =
            new TranslateTransition(
                Duration.millis(160),
                extensionFormPanel
            );

        slideOut.setFromY(
            extensionFormPanel.getTranslateY()
        );

        slideOut.setToY(-15);

        fadeOut.setOnFinished(event -> {

            extensionFormPanel.setVisible(false);
            extensionFormPanel.setManaged(false);
            extensionFormPanel.setMouseTransparent(true);

            extensionFormPanel.setOpacity(1);
            extensionFormPanel.setTranslateY(0);

            // This is the important fix:
            // Disable the entire overlay after closing.
            extensionOverlay.setVisible(false);
            extensionOverlay.setManaged(false);
            extensionOverlay.setMouseTransparent(true);

            selectedRecordId = -1;
            selectedItemName = null;
            selectedCurrentDueDate = null;

            extensionFormMessage.setText("");
            extensionFormMessage.setVisible(false);
            extensionFormMessage.setManaged(false);
        });

        fadeOut.play();
        slideOut.play();
    }

    // ==========================================
    // SHOW FORM MESSAGE
    // ==========================================

    private void showExtensionFormMessage(String message) {

        extensionFormMessage.setText(message);
        extensionFormMessage.setVisible(true);
        extensionFormMessage.setManaged(true);
    }

    // ==========================================
    // SUBMIT EXTENSION REQUEST
    // ==========================================

    @FXML
    private void submitExtensionRequest() {

        if (selectedRecordId <= 0) {

            showExtensionFormMessage(
                "Please select a borrowed item first."
            );

            return;
        }

        if (StudentSession.studentId == null ||
            StudentSession.studentId.isBlank()) {

            showExtensionFormMessage(
                "Unable to identify your student account. Please log in again."
            );

            return;
        }

        if (selectedCurrentDueDate == null) {

            showExtensionFormMessage(
                "The current return due date is unavailable. Please contact staff."
            );

            return;
        }

        String sql =
            "INSERT INTO extension_requests " +
            "(record_id, user_id, requested_days, request_date, status) " +
            "SELECT r.record_id, r.user_id, 2, CURRENT_TIMESTAMP, 'Pending' " +
            "FROM borrow_records r " +
            "INNER JOIN users u ON r.user_id = u.user_id " +
            "WHERE r.record_id = ? " +
            "AND u.student_id = ? " +
            "AND r.status = 'Borrowed' " +
            "AND r.return_date IS NULL " +
            "AND NOT EXISTS (" +
            "SELECT 1 FROM extension_requests er " +
            "WHERE er.record_id = r.record_id " +
            "AND er.status IN ('Pending', 'Approved')" +
            ")";

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement =
                 connection.prepareStatement(sql)) {

            statement.setInt(1, selectedRecordId);
            statement.setString(2, StudentSession.studentId);

            int rowsInserted = statement.executeUpdate();

            if (rowsInserted > 0) {

                extensionPageFeedback.setText(
                    "Your 2-day extension request for " +
                    selectedItemName +
                    " has been submitted successfully. Status: Pending Approval."
                );

                extensionPageFeedback.setVisible(true);
                extensionPageFeedback.setManaged(true);

                closeExtensionRequestForm();

                loadBorrowedItems();

            } else {

                showExtensionFormMessage(
                    "Your request could not be submitted. The item may no longer " +
                    "be eligible, or you may already have a pending or approved extension."
                );
            }

        } catch (SQLException e) {

            e.printStackTrace();

            showExtensionFormMessage(
                "Unable to submit your extension request. Please try again.\n" +
                e.getMessage()
            );
        }
    }

    // ==========================================
    // CANCEL RESERVATION
    // ==========================================

    private void cancelReservation(int requestId) {

        Alert confirmation =
            new Alert(Alert.AlertType.CONFIRMATION);

        confirmation.setTitle("Cancel Reservation");
        confirmation.setHeaderText("Cancel this reservation?");

        confirmation.setContentText(
            "Are you sure you want to cancel this reservation?"
        );

        ButtonType confirmButton = new ButtonType(
            "Confirm Cancellation",
            ButtonBar.ButtonData.OK_DONE
        );

        ButtonType cancelButton = new ButtonType(
            "Keep Reservation",
            ButtonBar.ButtonData.CANCEL_CLOSE
        );

        confirmation.getButtonTypes().setAll(
            confirmButton,
            cancelButton
        );

        Optional<ButtonType> result =
            confirmation.showAndWait();

        if (result.isEmpty() ||
            result.get() != confirmButton) {

            return;
        }

        String sql =
            "UPDATE borrow_requests " +
            "SET status = 'Cancelled' " +
            "WHERE request_id = ? " +
            "AND status = 'Reserved' " +
            "AND NOT EXISTS (" +
            "SELECT 1 FROM borrow_records " +
            "WHERE borrow_records.request_id = borrow_requests.request_id" +
            ")";

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement =
                 connection.prepareStatement(sql)) {

            statement.setInt(1, requestId);

            int updated = statement.executeUpdate();

            if (updated > 0) {

                showAlert(
                    Alert.AlertType.INFORMATION,
                    "Reservation Cancelled",
                    "Your reservation has been cancelled successfully."
                );

                loadBorrowedItems();

            } else {

                showAlert(
                    Alert.AlertType.WARNING,
                    "Unable to Cancel",
                    "This reservation can no longer be cancelled."
                );
            }

        } catch (SQLException e) {

            e.printStackTrace();

            showAlert(
                Alert.AlertType.ERROR,
                "Database Error",
                "Unable to cancel the reservation.\n\n" +
                e.getMessage()
            );
        }
    }

    // ==========================================
    // EMPTY MESSAGE
    // ==========================================

    private void showEmptyMessage() {

        VBox emptyBox = new VBox(10);

        emptyBox.setAlignment(Pos.CENTER);
        emptyBox.setPadding(new Insets(40));
        emptyBox.setMaxWidth(Double.MAX_VALUE);

        Label title = new Label("No borrowed items yet");
        title.getStyleClass().add("section-title");
        title.setMaxWidth(Double.MAX_VALUE);
        title.setAlignment(Pos.CENTER);
        title.setTextAlignment(TextAlignment.CENTER);

        Label description = new Label(
            "Your approved reservations and borrowed equipment " +
            "will appear here."
        );

        description.getStyleClass().add("section-subtitle");
        description.setWrapText(true);
        description.setMaxWidth(Double.MAX_VALUE);
        description.setAlignment(Pos.CENTER);
        description.setTextAlignment(TextAlignment.CENTER);

        emptyBox.getChildren().addAll(
            title,
            description
        );

        borrowedItemsGrid.add(emptyBox, 0, 0);

        GridPane.setColumnSpan(emptyBox, 2);
        GridPane.setHgrow(emptyBox, Priority.ALWAYS);
    }

    // ==========================================
    // HELPER METHODS
    // ==========================================

    private LocalDate getLocalDate(
        ResultSet result,
        String column
    ) throws SQLException {

        java.sql.Date date = result.getDate(column);

        return date != null
            ? date.toLocalDate()
            : null;
    }

    private String formatDate(LocalDate date) {

        return date != null
            ? date.format(dateFormatter)
            : "Not available";
    }

    private String getStatusStyle(String status) {

        if (status == null) {
            return "status-reserved";
        }

        switch (status.toLowerCase()) {

            case "approved":
                return "status-approved";

            case "reserved":
                return "status-reserved";

            case "borrowed":
                return "status-approved";

            default:
                return "status-reserved";
        }
    }

    private void showAlert(
        Alert.AlertType type,
        String title,
        String message
    ) {

        Alert alert = new Alert(type);

        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);

        alert.showAndWait();
    }

    // ==========================================
    // PAGE NAVIGATION
    // ==========================================

    @FXML
    private void showDashboard() throws IOException {
        App.setRoot("student-dashboard");
    }

    @FXML
    private void showBrowseItems() throws IOException {
        App.setRoot("browse-items");
    }

    @FXML
    private void showMyRequests() throws IOException {
        App.setRoot("my-requests");
    }

    @FXML
    private void showBorrowedReturns() throws IOException {
        App.setRoot("borrowed-returns");
    }

    @FXML
    private void showLiabilities() throws IOException {
        App.setRoot("liabilities");
    }
}
