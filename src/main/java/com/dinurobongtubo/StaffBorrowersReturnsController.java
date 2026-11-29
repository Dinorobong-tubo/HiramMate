package com.dinurobongtubo;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.PauseTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.TranslateTransition;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

public class StaffBorrowersReturnsController {

    // STAFF PROFILE
    @FXML private Label staffNameLabel;
    @FXML private Label staffIdLabel;
    @FXML private Label activeCountLabel;
    @FXML private Label overdueCountLabel;

    // SEARCH AND FILTER
    @FXML private TextField searchField;
    @FXML private ComboBox<String> filterComboBox;

    // BORROW RECORD TABLE
    @FXML private TableView<BorrowRecordRow> borrowersTable;

    @FXML private TableColumn<BorrowRecordRow, String> recordIdColumn;
    @FXML private TableColumn<BorrowRecordRow, String> borrowerColumn;
    @FXML private TableColumn<BorrowRecordRow, String> studentIdColumn;
    @FXML private TableColumn<BorrowRecordRow, String> itemColumn;
    @FXML private TableColumn<BorrowRecordRow, String> quantityColumn;
    @FXML private TableColumn<BorrowRecordRow, String> borrowDateColumn;
    @FXML private TableColumn<BorrowRecordRow, String> dueDateColumn;
    @FXML private TableColumn<BorrowRecordRow, String> statusColumn;

    // APPROVED PICKUP TABLE
    @FXML private TableView<PickupRequestRow> pickupRequestsTable;

    @FXML private TableColumn<PickupRequestRow, Integer> pickupRequestIdColumn;
    @FXML private TableColumn<PickupRequestRow, String> pickupStudentColumn;
    @FXML private TableColumn<PickupRequestRow, String> pickupItemColumn;
    @FXML private TableColumn<PickupRequestRow, Integer> pickupQuantityColumn;
    @FXML private TableColumn<PickupRequestRow, String> pickupDueDateColumn;

    // PICKUP / RETURN CONFIRMATION POPUP
    @FXML private StackPane confirmationOverlay;
    @FXML private VBox confirmationPanel;
    @FXML private Label confirmationTitle;
    @FXML private Label confirmationMessage;
    @FXML private Button confirmationCancelButton;
    @FXML private Button confirmationConfirmButton;

    // RETURN CONDITION POPUP
    @FXML private StackPane returnConditionOverlay;
    @FXML private VBox returnConditionPanel;
    @FXML private ComboBox<String> conditionComboBox;

    private PickupRequestRow pendingPickupRequest;
    private BorrowRecordRow pendingReturnRecord;

    private String confirmationMode = "PICKUP";

    // NOTIFICATION
    private StackPane activeToastLayer;
    private ParallelTransition toastAnimation;
    private PauseTransition toastPause;

    private final ObservableList<BorrowRecordRow> borrowRecords =
            FXCollections.observableArrayList();

    private FilteredList<BorrowRecordRow> filteredRecords;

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

        setupBorrowRecordTable();
        setupPickupTable();
        setupFilters();

        filteredRecords = new FilteredList<>(borrowRecords, p -> true);
        borrowersTable.setItems(filteredRecords);

        searchField.textProperty().addListener(
                (observable, oldValue, newValue) -> applyFilters()
        );

        filterComboBox.valueProperty().addListener(
                (observable, oldValue, newValue) -> applyFilters()
        );

        confirmationOverlay.setVisible(false);
        confirmationOverlay.setManaged(false);

        returnConditionOverlay.setVisible(false);
        returnConditionOverlay.setManaged(false);

        // FORCE THE CONDITION POPUP TO STAY SMALL
        returnConditionPanel.setMinWidth(360);
        returnConditionPanel.setPrefWidth(360);
        returnConditionPanel.setMaxWidth(360);

        returnConditionPanel.setMinHeight(0);
        returnConditionPanel.setPrefHeight(185);
        returnConditionPanel.setMaxHeight(200);

        conditionComboBox.setItems(
                FXCollections.observableArrayList("Good", "Damaged")
        );

        conditionComboBox.setValue("Good");

        loadApprovedRequests();
        loadBorrowRecords();
    }

    // SETUP BORROW RECORD TABLE
    private void setupBorrowRecordTable() {

        recordIdColumn.setCellValueFactory(
                new PropertyValueFactory<>("recordId"));

        borrowerColumn.setCellValueFactory(
                new PropertyValueFactory<>("borrower"));

        studentIdColumn.setCellValueFactory(
                new PropertyValueFactory<>("studentId"));

        itemColumn.setCellValueFactory(
                new PropertyValueFactory<>("itemName"));

        quantityColumn.setCellValueFactory(
                new PropertyValueFactory<>("quantity"));

        borrowDateColumn.setCellValueFactory(
                new PropertyValueFactory<>("borrowDate"));

        dueDateColumn.setCellValueFactory(
                new PropertyValueFactory<>("dueDate"));

        statusColumn.setCellValueFactory(
                new PropertyValueFactory<>("status"));
    }

    // SETUP APPROVED PICKUP TABLE
    private void setupPickupTable() {

        pickupRequestIdColumn.setCellValueFactory(
                new PropertyValueFactory<>("requestId"));

        pickupStudentColumn.setCellValueFactory(
                new PropertyValueFactory<>("student"));

        pickupItemColumn.setCellValueFactory(
                new PropertyValueFactory<>("item"));

        pickupQuantityColumn.setCellValueFactory(
                new PropertyValueFactory<>("quantity"));

        pickupDueDateColumn.setCellValueFactory(
                new PropertyValueFactory<>("dueDate"));
    }

    // SETUP FILTERS
    private void setupFilters() {

        filterComboBox.setItems(
                FXCollections.observableArrayList(
                        "All",
                        "Borrowed",
                        "Overdue",
                        "Returned"
                )
        );

        filterComboBox.setValue("All");
    }

    // LOAD APPROVED REQUESTS
    @FXML
    private void loadApprovedRequests() {

        ObservableList<PickupRequestRow> pickupList =
                FXCollections.observableArrayList();

        String sql =
                "SELECT br.request_id, u.full_name, i.item_name, " +
                "br.quantity, br.due_date " +
                "FROM borrow_requests br " +
                "JOIN users u ON br.user_id = u.user_id " +
                "JOIN items i ON br.item_id = i.item_id " +
                "WHERE br.status = 'Approved' " +
                "AND NOT EXISTS ( " +
                "    SELECT 1 FROM borrow_records r " +
                "    WHERE r.request_id = br.request_id " +
                ") " +
                "ORDER BY br.request_date DESC";

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {

            while (result.next()) {

                Date dueDate = result.getDate("due_date");

                pickupList.add(new PickupRequestRow(
                        result.getInt("request_id"),
                        result.getString("full_name"),
                        result.getString("item_name"),
                        result.getInt("quantity"),
                        dueDate == null ? "Not set" : dueDate.toString()
                ));
            }

            pickupRequestsTable.setItems(pickupList);

        } catch (SQLException e) {

            e.printStackTrace();

            showError(
                    "Database Error",
                    "Unable to load approved requests."
            );
        }
    }

    // OPEN CONFIRM PICKUP POPUP
    @FXML
    private void confirmPickup() {

        PickupRequestRow selected =
                pickupRequestsTable.getSelectionModel().getSelectedItem();

        if (selected == null) {

            showWarningNotification(
                    "No Request Selected",
                    "Please select an approved request first."
            );

            return;
        }

        pendingPickupRequest = selected;
        confirmationMode = "PICKUP";

        confirmationTitle.setText("Confirm Item Pickup");

        confirmationMessage.setText(
                "Are you sure you want to confirm this pickup?\n\n"
                + "Request ID: #" + selected.getRequestId()
                + "\nStudent: " + selected.getStudent()
                + "\nItem: " + selected.getItem()
                + "\nQuantity: " + selected.getQuantity()
                + "\n\nOnly confirm after the student physically receives the item."
        );

        confirmationConfirmButton.setText("Confirm Pickup");

        showConfirmationDialog();
    }

    // SHOW ANIMATED CENTER POPUP
    private void showConfirmationDialog() {

        confirmationOverlay.setManaged(true);
        confirmationOverlay.setVisible(true);
        confirmationOverlay.setMouseTransparent(false);

        confirmationPanel.setOpacity(0);
        confirmationPanel.setScaleX(0.88);
        confirmationPanel.setScaleY(0.88);
        confirmationPanel.setTranslateY(22);

        FadeTransition fade = new FadeTransition(
                Duration.millis(220),
                confirmationPanel
        );

        fade.setFromValue(0);
        fade.setToValue(1);

        ScaleTransition scale = new ScaleTransition(
                Duration.millis(250),
                confirmationPanel
        );

        scale.setFromX(0.88);
        scale.setFromY(0.88);
        scale.setToX(1);
        scale.setToY(1);

        TranslateTransition slide = new TranslateTransition(
                Duration.millis(250),
                confirmationPanel
        );

        slide.setFromY(22);
        slide.setToY(0);

        new ParallelTransition(fade, scale, slide).play();
    }

    // HANDLE SHARED CONFIRMATION BUTTON
    @FXML
    private void handleConfirmationConfirm() {

        if ("RETURN".equals(confirmationMode)) {

            confirmationOverlay.setVisible(false);
            confirmationOverlay.setManaged(false);

            showReturnConditionDialog();

        } else {

            confirmPickupAction();
        }
    }

    // CLOSE CONFIRMATION POPUP
    @FXML
    private void closeConfirmationDialog() {

        if (!confirmationOverlay.isVisible()) {
            pendingPickupRequest = null;
            pendingReturnRecord = null;
            confirmationMode = "PICKUP";
            return;
        }

        FadeTransition fade = new FadeTransition(
                Duration.millis(160),
                confirmationPanel
        );

        fade.setFromValue(1);
        fade.setToValue(0);

        fade.setOnFinished(event -> {

            confirmationOverlay.setVisible(false);
            confirmationOverlay.setManaged(false);

            pendingPickupRequest = null;
            pendingReturnRecord = null;
            confirmationMode = "PICKUP";
        });

        fade.play();
    }

    // HIDE POPUP AFTER SUCCESSFUL PICKUP
    private void hideConfirmationDialog() {

        confirmationOverlay.setVisible(false);
        confirmationOverlay.setManaged(false);

        pendingPickupRequest = null;
        pendingReturnRecord = null;

        confirmationMode = "PICKUP";
    }

    // SHOW RETURN CONDITION POPUP
    private void showReturnConditionDialog() {

        returnConditionOverlay.setManaged(true);
        returnConditionOverlay.setVisible(true);
        returnConditionOverlay.setMouseTransparent(false);

        conditionComboBox.setValue("Good");

        // KEEP POPUP COMPACT AND CENTERED
        returnConditionPanel.setMinWidth(360);
        returnConditionPanel.setPrefWidth(360);
        returnConditionPanel.setMaxWidth(360);

        returnConditionPanel.setMinHeight(0);
        returnConditionPanel.setPrefHeight(185);
        returnConditionPanel.setMaxHeight(200);

        returnConditionPanel.setOpacity(0);
        returnConditionPanel.setScaleX(0.88);
        returnConditionPanel.setScaleY(0.88);
        returnConditionPanel.setTranslateY(22);

        FadeTransition fade = new FadeTransition(
                Duration.millis(220),
                returnConditionPanel
        );

        fade.setFromValue(0);
        fade.setToValue(1);

        ScaleTransition scale = new ScaleTransition(
                Duration.millis(250),
                returnConditionPanel
        );

        scale.setFromX(0.88);
        scale.setFromY(0.88);
        scale.setToX(1);
        scale.setToY(1);

        TranslateTransition slide = new TranslateTransition(
                Duration.millis(250),
                returnConditionPanel
        );

        slide.setFromY(22);
        slide.setToY(0);

        new ParallelTransition(fade, scale, slide).play();
    }

    // CANCEL RETURN CONDITION POPUP
    @FXML
    private void closeReturnConditionDialog() {

        FadeTransition fade = new FadeTransition(
                Duration.millis(160),
                returnConditionPanel
        );

        fade.setFromValue(1);
        fade.setToValue(0);

        fade.setOnFinished(event -> {

            returnConditionOverlay.setVisible(false);
            returnConditionOverlay.setManaged(false);

            pendingReturnRecord = null;
            conditionComboBox.setValue("Good");
            confirmationMode = "PICKUP";
        });

        fade.play();
    }

    // CONFIRM RETURN CONDITION
    @FXML
    private void confirmReturnCondition() {

        if (pendingReturnRecord == null) {
            closeReturnConditionDialog();
            return;
        }

        String condition = conditionComboBox.getValue();

        if (condition == null || condition.isBlank()) {

            showWarningNotification(
                    "Invalid Condition",
                    "Please select the returned item's condition."
            );

            return;
        }

        int recordId = Integer.parseInt(
                pendingReturnRecord.getRecordId()
        );

        boolean damaged = condition.equalsIgnoreCase("Damaged");

        returnConditionOverlay.setVisible(false);
        returnConditionOverlay.setManaged(false);

        pendingReturnRecord = null;
        conditionComboBox.setValue("Good");
        confirmationMode = "PICKUP";

        completeReturn(recordId, damaged);
    }

    // SHOW SUCCESS NOTIFICATION
    private void showSuccessNotification(String title, String message) {
        showNotification(title, message, true);
    }

    // SHOW WARNING NOTIFICATION
    private void showWarningNotification(String title, String message) {
        showNotification(title, message, false);
    }

    // COMMON TOP-CENTER NOTIFICATION
    private void showNotification(
            String title,
            String message,
            boolean success
    ) {

        if (!(confirmationOverlay.getParent() instanceof StackPane)) {

            System.out.println(
                    "Notification error: confirmationOverlay parent is not a StackPane."
            );

            return;
        }

        StackPane root = (StackPane) confirmationOverlay.getParent();

        if (toastPause != null) {
            toastPause.stop();
            toastPause = null;
        }

        if (toastAnimation != null) {
            toastAnimation.stop();
            toastAnimation = null;
        }

        if (activeToastLayer != null) {
            root.getChildren().remove(activeToastLayer);
            activeToastLayer = null;
        }

        Label iconLabel = new Label(success ? "✓" : "!");

        iconLabel.setMinSize(32, 32);
        iconLabel.setPrefSize(32, 32);
        iconLabel.setMaxSize(32, 32);
        iconLabel.setAlignment(Pos.CENTER);

        if (success) {

            iconLabel.setStyle(
                    "-fx-background-color: #E8F5EC;" +
                    "-fx-background-radius: 50%;" +
                    "-fx-text-fill: #24834A;" +
                    "-fx-font-size: 16px;" +
                    "-fx-font-weight: bold;"
            );

        } else {

            iconLabel.setStyle(
                    "-fx-background-color: #FFF3DF;" +
                    "-fx-background-radius: 50%;" +
                    "-fx-text-fill: #C17A16;" +
                    "-fx-font-size: 16px;" +
                    "-fx-font-weight: bold;"
            );
        }

        Label titleLabel = new Label(title);

        titleLabel.setStyle(
                "-fx-font-size: 12px;" +
                "-fx-font-weight: bold;" +
                "-fx-text-fill: #B51F36;"
        );

        Label messageLabel = new Label(message);

        messageLabel.setWrapText(false);
        messageLabel.setMaxWidth(Double.MAX_VALUE);

        messageLabel.setStyle(
                "-fx-font-size: 10px;" +
                "-fx-text-fill: #666666;"
        );

        VBox textContainer = new VBox(3);

        textContainer.setAlignment(Pos.CENTER_LEFT);
        textContainer.getChildren().addAll(
                titleLabel,
                messageLabel
        );

        HBox notificationCard = new HBox(
                11,
                iconLabel,
                textContainer
        );

        notificationCard.setAlignment(Pos.CENTER_LEFT);
        notificationCard.setPadding(
                new Insets(10, 18, 10, 18)
        );

        notificationCard.setMinWidth(420);
        notificationCard.setPrefWidth(420);
        notificationCard.setMaxWidth(420);

        notificationCard.setMinHeight(62);
        notificationCard.setPrefHeight(62);
        notificationCard.setMaxHeight(62);

        notificationCard.setStyle(
                "-fx-background-color: white;" +
                "-fx-background-radius: 9;" +
                "-fx-border-color: #E8E8E8;" +
                "-fx-border-radius: 9;" +
                "-fx-border-width: 1;" +
                "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.16), 12, 0.1, 0, 3);"
        );

        StackPane toastLayer = new StackPane();

        toastLayer.setMinSize(0, 0);
        toastLayer.setMaxSize(
                Double.MAX_VALUE,
                Double.MAX_VALUE
        );

        toastLayer.prefWidthProperty().bind(root.widthProperty());
        toastLayer.prefHeightProperty().bind(root.heightProperty());

        toastLayer.setPickOnBounds(false);
        toastLayer.setMouseTransparent(true);

        toastLayer.getChildren().add(notificationCard);
        toastLayer.setAlignment(Pos.TOP_CENTER);

        toastLayer.setPadding(
                new Insets(18, 0, 0, 0)
        );

        StackPane.setAlignment(
                toastLayer,
                Pos.TOP_CENTER
        );

        activeToastLayer = toastLayer;
        root.getChildren().add(toastLayer);

        notificationCard.setOpacity(0);
        notificationCard.setTranslateY(-70);

        FadeTransition fadeIn = new FadeTransition(
                Duration.millis(300),
                notificationCard
        );

        fadeIn.setFromValue(0);
        fadeIn.setToValue(1);

        TranslateTransition slideIn = new TranslateTransition(
                Duration.millis(300),
                notificationCard
        );

        slideIn.setFromY(-70);
        slideIn.setToY(0);

        toastAnimation = new ParallelTransition(
                fadeIn,
                slideIn
        );

        toastAnimation.setOnFinished(event -> {

            toastPause = new PauseTransition(
                    Duration.seconds(2.5)
            );

            toastPause.setOnFinished(pauseEvent -> {

                FadeTransition fadeOut = new FadeTransition(
                        Duration.millis(300),
                        notificationCard
                );

                fadeOut.setFromValue(1);
                fadeOut.setToValue(0);

                TranslateTransition slideOut =
                        new TranslateTransition(
                                Duration.millis(300),
                                notificationCard
                        );

                slideOut.setFromY(0);
                slideOut.setToY(-70);

                toastAnimation = new ParallelTransition(
                        fadeOut,
                        slideOut
                );

                toastAnimation.setOnFinished(finishEvent -> {

                    root.getChildren().remove(toastLayer);

                    if (activeToastLayer == toastLayer) {
                        activeToastLayer = null;
                    }

                    toastAnimation = null;
                    toastPause = null;
                });

                toastAnimation.play();
            });

            toastPause.play();
        });

        toastAnimation.play();
    }

    // EXECUTE PICKUP AFTER STAFF CONFIRMS
    @FXML
    private void confirmPickupAction() {

        if (pendingPickupRequest == null) {
            closeConfirmationDialog();
            return;
        }

        int requestId = pendingPickupRequest.getRequestId();

        String checkSql =
                "SELECT br.user_id, br.item_id, br.quantity, " +
                "br.due_date, i.available_quantity " +
                "FROM borrow_requests br " +
                "JOIN items i ON br.item_id = i.item_id " +
                "WHERE br.request_id = ? " +
                "AND br.status = 'Approved' " +
                "FOR UPDATE";

        String duplicateSql =
                "SELECT record_id FROM borrow_records " +
                "WHERE request_id = ?";

        String insertSql =
                "INSERT INTO borrow_records " +
                "(request_id, user_id, item_id, quantity, " +
                "borrow_date, due_date, return_date, status) " +
                "VALUES (?, ?, ?, ?, ?, ?, NULL, 'Borrowed')";

        String stockSql =
                "UPDATE items " +
                "SET available_quantity = available_quantity - ? " +
                "WHERE item_id = ? " +
                "AND available_quantity >= ?";

        try (Connection connection = DatabaseConnection.getConnection()) {

            connection.setAutoCommit(false);

            try {

                int userId;
                int itemId;
                int quantity;
                int availableQuantity;
                Date dueDate;

                try (PreparedStatement statement =
                             connection.prepareStatement(checkSql)) {

                    statement.setInt(1, requestId);

                    try (ResultSet result = statement.executeQuery()) {

                        if (!result.next()) {
                            throw new SQLException(
                                    "This request is no longer approved."
                            );
                        }

                        userId = result.getInt("user_id");
                        itemId = result.getInt("item_id");
                        quantity = result.getInt("quantity");

                        availableQuantity =
                                result.getInt("available_quantity");

                        dueDate = result.getDate("due_date");
                    }
                }

                try (PreparedStatement statement =
                             connection.prepareStatement(duplicateSql)) {

                    statement.setInt(1, requestId);

                    try (ResultSet result = statement.executeQuery()) {

                        if (result.next()) {
                            throw new SQLException(
                                    "A borrow record already exists for this request."
                            );
                        }
                    }
                }

                if (dueDate == null) {
                    throw new SQLException(
                            "This request does not have a due date."
                    );
                }

                if (availableQuantity < quantity) {
                    throw new SQLException(
                            "Not enough available stock for this pickup."
                    );
                }

                try (PreparedStatement statement =
                             connection.prepareStatement(insertSql)) {

                    statement.setInt(1, requestId);
                    statement.setInt(2, userId);
                    statement.setInt(3, itemId);
                    statement.setInt(4, quantity);
                    statement.setDate(
                            5,
                            Date.valueOf(LocalDate.now())
                    );
                    statement.setDate(6, dueDate);

                    statement.executeUpdate();
                }

                try (PreparedStatement statement =
                             connection.prepareStatement(stockSql)) {

                    statement.setInt(1, quantity);
                    statement.setInt(2, itemId);
                    statement.setInt(3, quantity);

                    if (statement.executeUpdate() != 1) {
                        throw new SQLException(
                                "Unable to update item stock."
                        );
                    }
                }

                connection.commit();

                hideConfirmationDialog();

                loadApprovedRequests();
                loadBorrowRecords();

                showSuccessNotification(
                        "Pickup Successful!",
                        "The item pickup has been confirmed successfully."
                );

            } catch (Exception e) {

                connection.rollback();
                throw e;

            } finally {

                connection.setAutoCommit(true);
            }

        } catch (Exception e) {

            e.printStackTrace();

            hideConfirmationDialog();

            showError(
                    "Pickup Failed",
                    e.getMessage() == null
                            ? "Unable to confirm pickup."
                            : e.getMessage()
            );
        }
    }

    // LOAD BORROW RECORDS
    @FXML
    private void loadBorrowRecords() {

        borrowRecords.clear();

        String sql =
                "SELECT br.record_id, u.full_name, u.student_id, " +
                "i.item_name, br.quantity, br.borrow_date, " +
                "br.due_date, br.return_date " +
                "FROM borrow_records br " +
                "JOIN users u ON br.user_id = u.user_id " +
                "JOIN items i ON br.item_id = i.item_id " +
                "ORDER BY br.record_id DESC";

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {

            LocalDate today = LocalDate.now();

            while (result.next()) {

                int recordId = result.getInt("record_id");

                String borrower = result.getString("full_name");
                String studentId = result.getString("student_id");
                String itemName = result.getString("item_name");

                int quantity = result.getInt("quantity");

                Date borrowDateValue = result.getDate("borrow_date");
                Date dueDateValue = result.getDate("due_date");
                Date returnDateValue = result.getDate("return_date");

                String borrowDate = borrowDateValue == null
                        ? "-"
                        : borrowDateValue.toString();

                String dueDate = dueDateValue == null
                        ? "-"
                        : dueDateValue.toString();

                String status;

                if (returnDateValue != null) {

                    status = "Returned";

                } else if (dueDateValue != null &&
                        dueDateValue.toLocalDate().isBefore(today)) {

                    status = "Overdue";

                } else {

                    status = "Borrowed";
                }

                borrowRecords.add(new BorrowRecordRow(
                        String.valueOf(recordId),
                        borrower,
                        studentId,
                        itemName,
                        String.valueOf(quantity),
                        borrowDate,
                        dueDate,
                        status
                ));
            }

            updateSummary();
            applyFilters();

        } catch (SQLException e) {

            e.printStackTrace();

            showError(
                    "Database Error",
                    "Unable to load borrow records."
            );
        }
    }

    // UPDATE SUMMARY CARDS
    private void updateSummary() {

        int activeCount = 0;
        int overdueCount = 0;

        for (BorrowRecordRow record : borrowRecords) {

            if (record.getStatus().equals("Borrowed")) {
                activeCount++;
            }

            if (record.getStatus().equals("Overdue")) {
                activeCount++;
                overdueCount++;
            }
        }

        activeCountLabel.setText(String.valueOf(activeCount));
        overdueCountLabel.setText(String.valueOf(overdueCount));
    }

    // SEARCH AND FILTER
    private void applyFilters() {

        if (filteredRecords == null) {
            return;
        }

        String search = searchField.getText() == null
                ? ""
                : searchField.getText().toLowerCase().trim();

        String selectedFilter = filterComboBox.getValue();

        filteredRecords.setPredicate(record -> {

            boolean matchesSearch =
                    record.getBorrower().toLowerCase().contains(search)
                    || record.getStudentId().toLowerCase().contains(search)
                    || record.getItemName().toLowerCase().contains(search)
                    || record.getRecordId().contains(search);

            boolean matchesFilter =
                    selectedFilter == null
                    || selectedFilter.equals("All")
                    || record.getStatus().equals(selectedFilter);

            return matchesSearch && matchesFilter;
        });
    }

    // PROCESS RETURN
    @FXML
    private void processReturn() {

        BorrowRecordRow selectedRecord =
                borrowersTable.getSelectionModel().getSelectedItem();

        // USE NOTIFICATION, NOT A WINDOWS ALERT
        if (selectedRecord == null) {

            showWarningNotification(
                    "No Record Selected",
                    "Please choose a borrow record first."
            );

            return;
        }

        if (selectedRecord.getStatus().equals("Returned")) {

            showWarningNotification(
                    "Already Returned",
                    "This item has already been returned."
            );

            return;
        }

        pendingReturnRecord = selectedRecord;
        confirmationMode = "RETURN";

        confirmationTitle.setText("Confirm Item Return");

        confirmationMessage.setText(
                "Are you sure you want to process this item return?\n\n"
                + "Borrower: " + selectedRecord.getBorrower()
                + "\nItem: " + selectedRecord.getItemName()
                + "\nQuantity: " + selectedRecord.getQuantity()
                + "\n\nContinue processing this return?"
        );

        confirmationConfirmButton.setText("OK");

        showConfirmationDialog();
    }

    // SAVE RETURN TO DATABASE
    private void completeReturn(int recordId, boolean damaged) {

        String selectSql =
                "SELECT user_id, item_id, quantity, due_date, return_date " +
                "FROM borrow_records WHERE record_id = ? FOR UPDATE";

        String returnSql =
                "UPDATE borrow_records " +
                "SET return_date = ?, status = 'Returned' " +
                "WHERE record_id = ? AND return_date IS NULL";

        String stockSql =
                "UPDATE items SET available_quantity = " +
                "available_quantity + ? WHERE item_id = ?";

        String maintenanceSql =
                "UPDATE items SET item_condition = 'Maintenance' " +
                "WHERE item_id = ?";

        String liabilitySql =
                "INSERT INTO liabilities " +
                "(user_id, item_id, record_id, reason, amount, status) " +
                "VALUES (?, ?, ?, ?, ?, 'Pending')";

        try (Connection connection = DatabaseConnection.getConnection()) {

            connection.setAutoCommit(false);

            try {

                int userId;
                int itemId;
                int quantity;

                LocalDate dueDate;
                LocalDate today = LocalDate.now();

                try (PreparedStatement statement =
                             connection.prepareStatement(selectSql)) {

                    statement.setInt(1, recordId);

                    try (ResultSet result = statement.executeQuery()) {

                        if (!result.next()) {
                            throw new SQLException("Borrow record not found.");
                        }

                        if (result.getDate("return_date") != null) {
                            throw new SQLException(
                                    "This item has already been returned."
                            );
                        }

                        userId = result.getInt("user_id");
                        itemId = result.getInt("item_id");
                        quantity = result.getInt("quantity");

                        Date dueDateValue = result.getDate("due_date");

                        dueDate = dueDateValue == null
                                ? null
                                : dueDateValue.toLocalDate();
                    }
                }

                // MARK RECORD AS RETURNED
                try (PreparedStatement statement =
                             connection.prepareStatement(returnSql)) {

                    statement.setDate(1, Date.valueOf(today));
                    statement.setInt(2, recordId);

                    if (statement.executeUpdate() == 0) {
                        throw new SQLException(
                                "The return could not be processed."
                        );
                    }
                }

                // RESTORE RETURNED QUANTITY TO STOCK
                try (PreparedStatement statement =
                             connection.prepareStatement(stockSql)) {

                    statement.setInt(1, quantity);
                    statement.setInt(2, itemId);
                    statement.executeUpdate();
                }

                // MARK DAMAGED ITEM FOR MAINTENANCE
                if (damaged) {

                    try (PreparedStatement statement =
                                 connection.prepareStatement(maintenanceSql)) {

                        statement.setInt(1, itemId);
                        statement.executeUpdate();
                    }
                }

                // CREATE DAMAGE OR OVERDUE LIABILITY
                if (damaged) {

                    insertLiability(
                            connection,
                            liabilitySql,
                            userId,
                            itemId,
                            recordId,
                            "Damaged Equipment",
                            350.00
                    );

                } else if (dueDate != null && today.isAfter(dueDate)) {

                    long overdueDays =
                            ChronoUnit.DAYS.between(dueDate, today);

                    double amount = overdueDays * 50.00;

                    insertLiability(
                            connection,
                            liabilitySql,
                            userId,
                            itemId,
                            recordId,
                            "Overdue Fine (" + overdueDays + " days)",
                            amount
                    );
                }

                connection.commit();

                showSuccessNotification(
                        "Return Successful",
                        "The item return has been recorded successfully."
                );

                loadBorrowRecords();
                loadApprovedRequests();

            } catch (Exception e) {

                connection.rollback();
                throw e;

            } finally {

                connection.setAutoCommit(true);
            }

        } catch (Exception e) {

            e.printStackTrace();

            showError(
                    "Return Failed",
                    e.getMessage() == null
                            ? "Unable to process the return."
                            : e.getMessage()
            );
        }
    }

    // INSERT LIABILITY
    private void insertLiability(
            Connection connection,
            String sql,
            int userId,
            int itemId,
            int recordId,
            String reason,
            double amount
    ) throws SQLException {

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setInt(1, userId);
            statement.setInt(2, itemId);
            statement.setInt(3, recordId);
            statement.setString(4, reason);
            statement.setDouble(5, amount);

            statement.executeUpdate();
        }
    }

    // NAVIGATION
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
    private void showLiabilities() {
        navigateTo("staff-liabilities");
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

    // ALERTS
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

    // APPROVED PICKUP ROW MODEL
    public static class PickupRequestRow {

        private final int requestId;
        private final String student;
        private final String item;
        private final int quantity;
        private final String dueDate;

        public PickupRequestRow(
                int requestId,
                String student,
                String item,
                int quantity,
                String dueDate) {

            this.requestId = requestId;
            this.student = student;
            this.item = item;
            this.quantity = quantity;
            this.dueDate = dueDate;
        }

        public int getRequestId() {
            return requestId;
        }

        public String getStudent() {
            return student;
        }

        public String getItem() {
            return item;
        }

        public int getQuantity() {
            return quantity;
        }

        public String getDueDate() {
            return dueDate;
        }
    }

    // BORROW RECORD ROW MODEL
    public static class BorrowRecordRow {

        private final String recordId;
        private final String borrower;
        private final String studentId;
        private final String itemName;
        private final String quantity;
        private final String borrowDate;
        private final String dueDate;
        private final String status;

        public BorrowRecordRow(
                String recordId,
                String borrower,
                String studentId,
                String itemName,
                String quantity,
                String borrowDate,
                String dueDate,
                String status) {

            this.recordId = recordId;
            this.borrower = borrower;
            this.studentId = studentId;
            this.itemName = itemName;
            this.quantity = quantity;
            this.borrowDate = borrowDate;
            this.dueDate = dueDate;
            this.status = status;
        }

        public String getRecordId() {
            return recordId;
        }

        public String getBorrower() {
            return borrower;
        }

        public String getStudentId() {
            return studentId;
        }

        public String getItemName() {
            return itemName;
        }

        public String getQuantity() {
            return quantity;
        }

        public String getBorrowDate() {
            return borrowDate;
        }

        public String getDueDate() {
            return dueDate;
        }

        public String getStatus() {
            return status;
        }
    }
}
