package com.dinurobongtubo;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.TranslateTransition;
import javafx.animation.PauseTransition;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

public class StaffLiabilitiesController {

    // STAFF PROFILE
    @FXML private Label staffNameLabel;
    @FXML private Label staffIdLabel;

    // SUMMARY CARDS
    @FXML private Label pendingCountLabel;
    @FXML private Label outstandingAmountLabel;
    @FXML private Label settledCountLabel;

    // SEARCH AND FILTER
    @FXML private TextField searchField;
    @FXML private ComboBox<String> filterComboBox;

    // LIABILITY TABLE
    @FXML private TableView<LiabilityRow> liabilitiesTable;

    @FXML private TableColumn<LiabilityRow, String> liabilityIdColumn;
    @FXML private TableColumn<LiabilityRow, String> studentColumn;
    @FXML private TableColumn<LiabilityRow, String> studentIdColumn;
    @FXML private TableColumn<LiabilityRow, String> itemColumn;
    @FXML private TableColumn<LiabilityRow, String> reasonColumn;
    @FXML private TableColumn<LiabilityRow, String> amountColumn;
    @FXML private TableColumn<LiabilityRow, String> statusColumn;

    // POPUP OVERLAY
    @FXML private StackPane popupOverlay;
    @FXML private VBox popupPanel;

    @FXML private Label popupTitleLabel;
    @FXML private Label popupMessageLabel;

    // SETTLE LIABILITY CONTENT
    @FXML private VBox settleDetails;

    @FXML private Label settleStudentLabel;
    @FXML private Label settleStudentIdLabel;
    @FXML private Label settleReasonLabel;
    @FXML private Label settleAmountLabel;

    // ASSESS LIABILITY CONTENT
    @FXML private VBox assessForm;

    @FXML private TextField studentIdInput;
    @FXML private ComboBox<String> reasonInput;
    @FXML private TextField amountInput;

    // POPUP BUTTONS
    @FXML private Button popupConfirmButton;
    @FXML private Button popupSaveButton;

    private LiabilityRow pendingLiability;

    private final ObservableList<LiabilityRow> liabilities =
            FXCollections.observableArrayList();

    private FilteredList<LiabilityRow> filteredLiabilities;

    // NOTIFICATION
    private Pane notificationParent;
    private Label notificationLabel;
    private PauseTransition notificationTimer;

    // INITIALIZE
    @FXML
    public void initialize() {

        staffNameLabel.setText(
                StaffSession.fullName == null
                        ? "Staff"
                        : StaffSession.fullName
        );

        staffIdLabel.setText(
                StaffSession.studentId == null
                        ? ""
                        : StaffSession.studentId
        );

        setupTable();
        setupFilters();
        setupNotification();

        filteredLiabilities =
                new FilteredList<>(liabilities, item -> true);

        liabilitiesTable.setItems(filteredLiabilities);

        searchField.textProperty().addListener(
                (observable, oldValue, newValue) -> applyFilters()
        );

        filterComboBox.valueProperty().addListener(
                (observable, oldValue, newValue) -> applyFilters()
        );

        popupOverlay.setVisible(false);
        popupOverlay.setManaged(false);

        loadLiabilities();
    }

    // ==========================================
    // NOTIFICATION SETUP
    // ==========================================

    private void setupNotification() {

        // Get the parent layout of the popup overlay.
        if (!(popupOverlay.getParent() instanceof Pane)) {
            System.out.println(
                    "Notification setup failed: popup parent is not a Pane."
            );
            return;
        }

        notificationParent = (Pane) popupOverlay.getParent();

        notificationLabel = new Label();

        notificationLabel.setStyle(
                "-fx-background-color: #B51F36;" +
                "-fx-text-fill: white;" +
                "-fx-font-size: 13px;" +
                "-fx-font-weight: bold;" +
                "-fx-padding: 13px 22px;" +
                "-fx-background-radius: 8px;" +
                "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.22), 12, 0, 0, 4);"
        );

        notificationLabel.setOpacity(0);
        notificationLabel.setVisible(false);
        notificationLabel.setManaged(false);
        notificationLabel.setMouseTransparent(true);

        // Add the notification directly to the existing page.
        notificationParent.getChildren().add(notificationLabel);

        // Keep the notification horizontally centered.
        notificationParent.widthProperty().addListener(
                (observable, oldValue, newValue) ->
                        positionNotification()
        );

        notificationLabel.widthProperty().addListener(
                (observable, oldValue, newValue) ->
                        positionNotification()
        );
    }

    // POSITION NOTIFICATION AT TOP CENTER
    private void positionNotification() {

        if (notificationParent == null || notificationLabel == null) {
            return;
        }

        double x =
                (notificationParent.getWidth()
                        - notificationLabel.getWidth()) / 2;

        notificationLabel.relocate(x, 24);
    }

    // ==========================================
    // SHOW NOTIFICATION
    // ==========================================

    private void showNotification(String message) {

        if (notificationLabel == null) {
            System.out.println("Notification: " + message);
            return;
        }

        // Stop the previous notification timer.
        if (notificationTimer != null) {
            notificationTimer.stop();
        }

        notificationLabel.setText(message);
        notificationLabel.setVisible(true);

        notificationLabel.setOpacity(0);
        notificationLabel.setTranslateY(-15);

        // Make sure the label has its correct size.
        notificationLabel.applyCss();
        notificationLabel.autosize();

        positionNotification();

        // FADE IN
        FadeTransition fadeIn = new FadeTransition(
                Duration.millis(200),
                notificationLabel
        );

        fadeIn.setFromValue(0);
        fadeIn.setToValue(1);

        // SLIDE DOWN
        TranslateTransition slideIn = new TranslateTransition(
                Duration.millis(200),
                notificationLabel
        );

        slideIn.setFromY(-15);
        slideIn.setToY(0);

        ParallelTransition entrance =
                new ParallelTransition(fadeIn, slideIn);

        entrance.play();

        // WAIT BEFORE HIDING
        notificationTimer = new PauseTransition(
                Duration.seconds(2.5)
        );

        notificationTimer.setOnFinished(event -> {

            // FADE OUT
            FadeTransition fadeOut = new FadeTransition(
                    Duration.millis(250),
                    notificationLabel
            );

            fadeOut.setFromValue(1);
            fadeOut.setToValue(0);

            // SLIDE UP
            TranslateTransition slideOut = new TranslateTransition(
                    Duration.millis(250),
                    notificationLabel
            );

            slideOut.setFromY(0);
            slideOut.setToY(-10);

            ParallelTransition exit =
                    new ParallelTransition(fadeOut, slideOut);

            exit.setOnFinished(e -> {
                notificationLabel.setVisible(false);
                notificationLabel.setTranslateY(0);
            });

            exit.play();
        });

        notificationTimer.play();
    }

    // ==========================================
    // SETUP TABLE
    // ==========================================

    private void setupTable() {

        liabilityIdColumn.setCellValueFactory(
                new PropertyValueFactory<>("liabilityId")
        );

        studentColumn.setCellValueFactory(
                new PropertyValueFactory<>("studentName")
        );

        studentIdColumn.setCellValueFactory(
                new PropertyValueFactory<>("studentId")
        );

        itemColumn.setCellValueFactory(
                new PropertyValueFactory<>("itemName")
        );

        reasonColumn.setCellValueFactory(
                new PropertyValueFactory<>("reason")
        );

        amountColumn.setCellValueFactory(
                new PropertyValueFactory<>("amount")
        );

        statusColumn.setCellValueFactory(
                new PropertyValueFactory<>("status")
        );
    }

    // ==========================================
    // SETUP FILTERS
    // ==========================================

    private void setupFilters() {

        filterComboBox.setItems(
                FXCollections.observableArrayList(
                        "All",
                        "Pending",
                        "Settled"
                )
        );

        filterComboBox.setValue("All");
    }

    // ==========================================
    // LOAD LIABILITIES
    // ==========================================

    @FXML
    private void loadLiabilities() {

        liabilities.clear();

        String sql =
                "SELECT l.liability_id, " +
                "u.full_name, u.student_id, " +
                "i.item_name, l.reason, l.amount, " +
                "l.created_at, l.status " +
                "FROM liabilities l " +
                "JOIN users u ON l.user_id = u.user_id " +
                "LEFT JOIN items i ON l.item_id = i.item_id " +
                "ORDER BY l.liability_id DESC";

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {

            while (result.next()) {

                String itemName = result.getString("item_name");

                if (itemName == null) {
                    itemName = "N/A";
                }

                BigDecimal amount = result.getBigDecimal("amount");

                if (amount == null) {
                    amount = BigDecimal.ZERO;
                }

                String formattedAmount =
                        "₱" + amount.toPlainString();

                String dateCreated =
                        result.getString("created_at");

                if (dateCreated == null) {
                    dateCreated = "-";
                } else if (dateCreated.length() >= 10) {
                    dateCreated = dateCreated.substring(0, 10);
                }

                liabilities.add(
                        new LiabilityRow(
                                String.valueOf(
                                        result.getInt("liability_id")
                                ),
                                result.getString("full_name"),
                                result.getString("student_id"),
                                itemName,
                                result.getString("reason"),
                                formattedAmount,
                                dateCreated,
                                result.getString("status")
                        )
                );
            }

            updateSummary();
            applyFilters();

        } catch (SQLException e) {

            e.printStackTrace();

            showError(
                    "Database Error",
                    "Unable to load student liabilities."
            );
        }
    }

    // ==========================================
    // UPDATE SUMMARY CARDS
    // ==========================================

    private void updateSummary() {

        int pending = 0;
        int settled = 0;

        BigDecimal outstanding = BigDecimal.ZERO;

        for (LiabilityRow liability : liabilities) {

            if ("Pending".equalsIgnoreCase(liability.getStatus())) {

                pending++;

                try {

                    String amountText =
                            liability.getAmount()
                                    .replace("₱", "")
                                    .trim();

                    outstanding = outstanding.add(
                            new BigDecimal(amountText)
                    );

                } catch (NumberFormatException e) {
                    e.printStackTrace();
                }

            } else if ("Settled".equalsIgnoreCase(
                    liability.getStatus())) {

                settled++;
            }
        }

        pendingCountLabel.setText(String.valueOf(pending));

        outstandingAmountLabel.setText(
                "₱" + outstanding.toPlainString()
        );

        settledCountLabel.setText(String.valueOf(settled));
    }

    // ==========================================
    // SEARCH AND FILTER
    // ==========================================

    private void applyFilters() {

        if (filteredLiabilities == null) {
            return;
        }

        String search = searchField.getText() == null
                ? ""
                : searchField.getText().toLowerCase().trim();

        String selectedFilter = filterComboBox.getValue();

        filteredLiabilities.setPredicate(liability -> {

            boolean matchesSearch =
                    liability.getLiabilityId().toLowerCase().contains(search)
                    || liability.getStudentName().toLowerCase().contains(search)
                    || liability.getStudentId().toLowerCase().contains(search)
                    || liability.getItemName().toLowerCase().contains(search)
                    || liability.getReason().toLowerCase().contains(search);

            boolean matchesStatus =
                    selectedFilter == null
                    || selectedFilter.equals("All")
                    || liability.getStatus().equalsIgnoreCase(selectedFilter);

            return matchesSearch && matchesStatus;
        });
    }

    // ==========================================
    // POPUP ANIMATION
    // ==========================================

    private void showPopup() {

        popupOverlay.setManaged(true);
        popupOverlay.setVisible(true);
        popupOverlay.setMouseTransparent(false);

        popupPanel.setOpacity(0);
        popupPanel.setScaleX(0.88);
        popupPanel.setScaleY(0.88);
        popupPanel.setTranslateY(22);

        FadeTransition fade = new FadeTransition(
                Duration.millis(220),
                popupPanel
        );

        fade.setFromValue(0);
        fade.setToValue(1);

        ScaleTransition scale = new ScaleTransition(
                Duration.millis(250),
                popupPanel
        );

        scale.setFromX(0.88);
        scale.setFromY(0.88);
        scale.setToX(1);
        scale.setToY(1);

        TranslateTransition slide = new TranslateTransition(
                Duration.millis(250),
                popupPanel
        );

        slide.setFromY(22);
        slide.setToY(0);

        new ParallelTransition(
                fade,
                scale,
                slide
        ).play();
    }

    // ==========================================
    // CLOSE POPUP
    // ==========================================

    @FXML
    private void closePopup() {

        if (!popupOverlay.isVisible()) {
            pendingLiability = null;
            return;
        }

        FadeTransition fade = new FadeTransition(
                Duration.millis(160),
                popupPanel
        );

        fade.setFromValue(1);
        fade.setToValue(0);

        TranslateTransition slide = new TranslateTransition(
                Duration.millis(160),
                popupPanel
        );

        slide.setFromY(0);
        slide.setToY(12);

        ParallelTransition animation =
                new ParallelTransition(fade, slide);

        animation.setOnFinished(event -> {

            popupOverlay.setVisible(false);
            popupOverlay.setManaged(false);

            pendingLiability = null;
        });

        animation.play();
    }

    // HIDE POPUP IMMEDIATELY
    private void hidePopup() {

        popupOverlay.setVisible(false);
        popupOverlay.setManaged(false);

        pendingLiability = null;
    }

    // ==========================================
    // SETTLE LIABILITY
    // ==========================================

    @FXML
    private void settleLiability() {

        LiabilityRow selected =
                liabilitiesTable.getSelectionModel().getSelectedItem();

        if (selected == null) {

            showNotification(
                    "Please select a liability first."
            );

            return;
        }

        if (!selected.getStatus().equalsIgnoreCase("Pending")) {

            showNotification(
                    "This liability has already been settled."
            );

            return;
        }

        pendingLiability = selected;

        popupTitleLabel.setText("Settle Liability");

        popupMessageLabel.setText(
                "Review the liability details before confirming payment settlement."
        );

        settleStudentLabel.setText(selected.getStudentName());
        settleStudentIdLabel.setText(selected.getStudentId());
        settleReasonLabel.setText(selected.getReason());
        settleAmountLabel.setText(selected.getAmount());

        settleDetails.setVisible(true);
        settleDetails.setManaged(true);

        assessForm.setVisible(false);
        assessForm.setManaged(false);

        popupConfirmButton.setVisible(true);
        popupConfirmButton.setManaged(true);
        popupConfirmButton.setText("Confirm Settlement");

        popupSaveButton.setVisible(false);
        popupSaveButton.setManaged(false);

        showPopup();
    }

    // ==========================================
    // CONFIRM SETTLEMENT
    // ==========================================

    @FXML
    private void confirmSettlement() {

        if (pendingLiability == null) {
            closePopup();
            return;
        }

        String sql =
                "UPDATE liabilities " +
                "SET status = 'Settled', " +
                "settled_at = CURRENT_TIMESTAMP " +
                "WHERE liability_id = ? AND status = 'Pending'";

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setInt(
                    1,
                    Integer.parseInt(
                            pendingLiability.getLiabilityId()
                    )
            );

            int updated = statement.executeUpdate();

            hidePopup();

            if (updated > 0) {

                loadLiabilities();

                showInformation(
                        "Payment Settled",
                        "The liability has been marked as settled."
                );

            } else {

                loadLiabilities();

                showWarning(
                        "Unable to Settle",
                        "This liability may already have been updated."
                );
            }

        } catch (SQLException e) {

            e.printStackTrace();

            hidePopup();

            showError(
                    "Database Error",
                    "Unable to settle this liability."
            );
        }
    }

    // ==========================================
    // CALCULATE AND ASSESS LIABILITY
    // ==========================================

    @FXML
    private void openCalculateLiability() {

        pendingLiability = null;

        popupTitleLabel.setText("Calculate & Assess Liability");

        popupMessageLabel.setText(
                "Enter the student's information and the assessed liability amount."
        );

        studentIdInput.clear();
        amountInput.clear();

        reasonInput.setItems(
                FXCollections.observableArrayList(
                        "Overdue Fine",
                        "Damaged Equipment",
                        "Lost Accessory/Part"
                )
        );

        reasonInput.setValue("Overdue Fine");

        settleDetails.setVisible(false);
        settleDetails.setManaged(false);

        assessForm.setVisible(true);
        assessForm.setManaged(true);

        popupConfirmButton.setVisible(false);
        popupConfirmButton.setManaged(false);

        popupSaveButton.setVisible(true);
        popupSaveButton.setManaged(true);

        showPopup();
    }

    // ==========================================
    // SAVE NEW LIABILITY
    // ==========================================

    @FXML
    private void saveAssessedLiability() {

        String studentId = studentIdInput.getText() == null
                ? ""
                : studentIdInput.getText().trim();

        String reason = reasonInput.getValue();

        String amountText = amountInput.getText() == null
                ? ""
                : amountInput.getText().trim();

        if (studentId.isEmpty()) {

            showWarning(
                    "Missing Student ID",
                    "Please enter a student ID."
            );

            return;
        }

        if (reason == null || reason.trim().isEmpty()) {

            showWarning(
                    "Missing Liability Reason",
                    "Please select a liability reason."
            );

            return;
        }

        BigDecimal amount;

        try {

            amount = new BigDecimal(amountText);

            if (amount.compareTo(BigDecimal.ZERO) <= 0) {

                showWarning(
                        "Invalid Amount",
                        "The amount must be greater than zero."
                );

                return;
            }

        } catch (NumberFormatException e) {

            showWarning(
                    "Invalid Amount",
                    "Please enter a valid number, such as 150 or 350.00."
            );

            return;
        }

        int userId;

        String studentSql =
                "SELECT user_id FROM users WHERE student_id = ?";

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(studentSql)) {

            statement.setString(1, studentId);

            try (ResultSet result = statement.executeQuery()) {

                if (!result.next()) {

                    showWarning(
                            "Student Not Found",
                            "No student account was found with that ID."
                    );

                    return;
                }

                userId = result.getInt("user_id");
            }

        } catch (SQLException e) {

            e.printStackTrace();

            showError(
                    "Database Error",
                    "Unable to find the student."
            );

            return;
        }

        String insertSql =
                "INSERT INTO liabilities " +
                "(user_id, reason, amount, status) " +
                "VALUES (?, ?, ?, 'Pending')";

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(insertSql)) {

            statement.setInt(1, userId);
            statement.setString(2, reason);
            statement.setBigDecimal(3, amount);

            statement.executeUpdate();

            hidePopup();

            loadLiabilities();

            showInformation(
                    "Liability Created",
                    "The liability has been added successfully."
            );

        } catch (SQLException e) {

            e.printStackTrace();

            showError(
                    "Database Error",
                    "Unable to create the liability record."
            );
        }
    }

    // ==========================================
    // SIDEBAR NAVIGATION
    // ==========================================

    @FXML
    private void showDashboard() {
        navigateTo("staff-dashboard");
    }

    @FXML
    private void showItems() {
        navigateTo("staff-items");
    }

    @FXML
    private void showRequests() {
        navigateTo("staff-requests");
    }

    @FXML
    private void showBorrowersReturns() {
        navigateTo("staff-borrowers-returns");
    }

    private void navigateTo(String page) {

        try {

            App.setRoot(page);

        } catch (Exception e) {

            e.printStackTrace();

            showError(
                    "Navigation Error",
                    "Unable to open " + page + "."
            );
        }
    }

    // LOGOUT
    @FXML
    private void logout() {
        navigateTo("primary");
    }

    // ==========================================
    // ALERTS
    // ==========================================

    private void showInformation(String title, String message) {

        Alert alert = new Alert(Alert.AlertType.INFORMATION);

        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);

        alert.showAndWait();
    }

    private void showWarning(String title, String message) {

        Alert alert = new Alert(Alert.AlertType.WARNING);

        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);

        alert.showAndWait();
    }

    private void showError(String title, String message) {

        Alert alert = new Alert(Alert.AlertType.ERROR);

        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);

        alert.showAndWait();
    }

    // ==========================================
    // LIABILITY ROW MODEL
    // ==========================================

    public static class LiabilityRow {

        private final String liabilityId;
        private final String studentName;
        private final String studentId;
        private final String itemName;
        private final String reason;
        private final String amount;
        private final String dateCreated;
        private final String status;

        public LiabilityRow(
                String liabilityId,
                String studentName,
                String studentId,
                String itemName,
                String reason,
                String amount,
                String dateCreated,
                String status) {

            this.liabilityId = liabilityId;
            this.studentName = studentName;
            this.studentId = studentId;
            this.itemName = itemName;
            this.reason = reason;
            this.amount = amount;
            this.dateCreated = dateCreated;
            this.status = status;
        }

        public String getLiabilityId() {
            return liabilityId;
        }

        public String getStudentName() {
            return studentName;
        }

        public String getStudentId() {
            return studentId;
        }

        public String getItemName() {
            return itemName;
        }

        public String getReason() {
            return reason;
        }

        public String getAmount() {
            return amount;
        }

        public String getDateCreated() {
            return dateCreated;
        }

        public String getStatus() {
            return status;
        }
    }
}
