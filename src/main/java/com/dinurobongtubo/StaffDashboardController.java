package com.dinurobongtubo;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import javafx.animation.FadeTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.TranslateTransition;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

public class StaffDashboardController {

    // STAFF PROFILE
    @FXML private Label staffNameLabel;
    @FXML private Label staffIdLabel;

    // SUMMARY LABELS
    @FXML private Label availableLabel;
    @FXML private Label borrowedLabel;
    @FXML private Label overdueLabel;
    @FXML private Label reservedLabel;
    @FXML private Label pendingLabel;

    // SEARCH
    @FXML private TextField searchField;

    // MAIN CONFIRMATION OVERLAY
    @FXML private StackPane confirmationOverlay;

    // BORROW REQUEST TABLE
    @FXML private TableView<RequestRow> requestsTable;
    @FXML private TableColumn<RequestRow, String> borrowerColumn;
    @FXML private TableColumn<RequestRow, String> itemColumn;
    @FXML private TableColumn<RequestRow, String> dueDateColumn;
    @FXML private TableColumn<RequestRow, String> statusColumn;
    @FXML private TableColumn<RequestRow, Void> actionColumn;

    // BORROW CONFIRMATION DIALOG
    @FXML private VBox borrowConfirmationPanel;
    @FXML private Label borrowConfirmationTitle;
    @FXML private Label borrowConfirmationMessage;
    @FXML private Button borrowConfirmButton;
    @FXML private Button borrowCancelButton;

    private RequestRow selectedBorrowRequest;
    private String selectedBorrowDecision;

    // EXTENSION REQUEST TABLE
    @FXML private TableView<ExtensionRow> extensionRequestsTable;
    @FXML private TableColumn<ExtensionRow, String> extensionStudentColumn;
    @FXML private TableColumn<ExtensionRow, String> extensionItemColumn;
    @FXML private TableColumn<ExtensionRow, String> extensionDaysColumn;
    @FXML private TableColumn<ExtensionRow, String> extensionDateColumn;
    @FXML private TableColumn<ExtensionRow, String> extensionStatusColumn;
    @FXML private TableColumn<ExtensionRow, Void> extensionActionColumn;

    // EXTENSION CONFIRMATION DIALOG
    @FXML private VBox extensionConfirmationPanel;
    @FXML private Label extensionConfirmationTitle;
    @FXML private Label extensionConfirmationMessage;
    @FXML private Button extensionConfirmButton;
    @FXML private Button extensionCancelButton;

    private ExtensionRow selectedExtensionRequest;
    private String selectedExtensionDecision;

    // ACTIVE BORROWER CARDS
    @FXML private HBox activeBorrowersContainer;
    @FXML private Label borrowerEmptyLabel;

    // DATA
    private final ObservableList<RequestRow> requestList =
            FXCollections.observableArrayList();

    private final ObservableList<BorrowerRow> borrowerList =
            FXCollections.observableArrayList();

    private final ObservableList<ExtensionRow> extensionList =
            FXCollections.observableArrayList();

    private FilteredList<RequestRow> filteredRequests;
    private FilteredList<BorrowerRow> filteredBorrowers;

    // INITIALIZE
    @FXML
    public void initialize() {

        if (StaffSession.fullName != null) {
            staffNameLabel.setText(StaffSession.fullName);
        }

        if (StaffSession.studentId != null) {
            staffIdLabel.setText(StaffSession.studentId);
        }

        confirmationOverlay.setVisible(false);
        confirmationOverlay.setManaged(false);

        borrowConfirmationPanel.setVisible(false);
        borrowConfirmationPanel.setManaged(false);

        extensionConfirmationPanel.setVisible(false);
        extensionConfirmationPanel.setManaged(false);

        setupRequestTable();
        setupExtensionTable();
        setupSearch();

        loadDashboard();
    }

    // SET UP BORROW REQUEST TABLE
    private void setupRequestTable() {

        borrowerColumn.setCellValueFactory(
                new PropertyValueFactory<>("borrower"));

        itemColumn.setCellValueFactory(
                new PropertyValueFactory<>("item"));

        dueDateColumn.setCellValueFactory(
                new PropertyValueFactory<>("dueDate"));

        statusColumn.setCellValueFactory(
                new PropertyValueFactory<>("status"));

        statusColumn.setCellFactory(column ->
                new TableCell<RequestRow, String>() {

            @Override
            protected void updateItem(String status, boolean empty) {

                super.updateItem(status, empty);

                if (empty || status == null) {
                    setGraphic(null);
                    setText(null);
                    return;
                }

                Label badge = new Label(status);

                switch (status) {
                    case "Pending":
                        badge.getStyleClass().add("status-pending");
                        break;
                    case "Approved":
                        badge.getStyleClass().add("status-approved");
                        break;
                    case "Reserved":
                        badge.getStyleClass().add("status-reserved");
                        break;
                    case "Overdue":
                        badge.getStyleClass().add("status-overdue");
                        break;
                    default:
                        badge.getStyleClass().add("status-other");
                        break;
                }

                setText(null);
                setGraphic(badge);
            }
        });

        actionColumn.setCellFactory(column ->
                new TableCell<RequestRow, Void>() {

            private final Button acceptButton = new Button("Accept");
            private final Button rejectButton = new Button("Reject");
            private final Button monitorButton =
                    new Button("Monitor Borrower");

            private final HBox buttons = new HBox(7);

            {
                acceptButton.getStyleClass().add("approve-button");
                rejectButton.getStyleClass().add("reject-button");
                monitorButton.getStyleClass().add("outline-button");

                acceptButton.setOnAction(event -> {
                    RequestRow row = getTableView()
                            .getItems().get(getIndex());
                    showBorrowConfirmation(row, "Approved");
                });

                rejectButton.setOnAction(event -> {
                    RequestRow row = getTableView()
                            .getItems().get(getIndex());
                    showBorrowConfirmation(row, "Rejected");
                });

                monitorButton.setOnAction(event ->
                        showBorrowersReturns());
            }

            @Override
            protected void updateItem(Void item, boolean empty) {

                super.updateItem(item, empty);

                buttons.getChildren().clear();

                if (empty || getIndex() < 0
                        || getIndex() >= getTableView().getItems().size()) {
                    setGraphic(null);
                    return;
                }

                RequestRow row = getTableView()
                        .getItems().get(getIndex());

                if ("Pending".equals(row.getStatus())) {
                    buttons.getChildren().addAll(
                            acceptButton, rejectButton);
                } else {
                    buttons.getChildren().add(monitorButton);
                }

                setGraphic(buttons);
            }
        });

        filteredRequests = new FilteredList<>(requestList, row -> true);
        requestsTable.setItems(filteredRequests);

        requestsTable.setColumnResizePolicy(
                TableView.CONSTRAINED_RESIZE_POLICY);
    }

    // SHOW COMPACT CENTERED BORROW CONFIRMATION
    private void showBorrowConfirmation(
            RequestRow row,
            String decision) {

        if (row == null || confirmationOverlay.isVisible()) {
            return;
        }

        selectedBorrowRequest = row;
        selectedBorrowDecision = decision;

        borrowConfirmationTitle.setText(
                decision.equals("Approved")
                        ? "Accept this borrow request?"
                        : "Reject this borrow request?"
        );

        // SHORTER MESSAGE: REMOVED DEPARTMENT AND BLOCK
        borrowConfirmationMessage.setText(
                row.getFullName()
                + " (" + row.getStudentId() + ")"
                + "\n"
                + row.getItem()
                + " • Due: " + row.getDueDate()
                + "\n\n"
                + "Are you sure you want to "
                + decision.toLowerCase()
                + " this request?"
        );

        borrowConfirmButton.setText(
                decision.equals("Approved")
                        ? "Accept Request"
                        : "Reject Request"
        );

        borrowConfirmButton.getStyleClass().remove("approve-button");
        borrowConfirmButton.getStyleClass().remove("reject-button");

        borrowConfirmButton.getStyleClass().add(
                decision.equals("Approved")
                        ? "approve-button"
                        : "reject-button"
        );

        borrowConfirmButton.setDisable(false);
        borrowConfirmButton.setVisible(true);
        borrowConfirmButton.setManaged(true);

        borrowCancelButton.setText("Cancel");

        showConfirmationDialog(borrowConfirmationPanel);
    }

    // CONFIRM BORROW REQUEST
    @FXML
    private void confirmBorrowRequest() {

        if (selectedBorrowRequest == null
                || selectedBorrowDecision == null) {
            return;
        }

        RequestRow row = selectedBorrowRequest;
        String decision = selectedBorrowDecision;

        borrowConfirmButton.setDisable(true);
        borrowConfirmButton.setText("Processing...");

        String sql =
                "UPDATE borrow_requests "
              + "SET status = ? "
              + "WHERE request_id = ? "
              + "AND status = 'Pending'";

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, decision);
            statement.setInt(2, Integer.parseInt(row.getRequestId()));

            int updatedRows = statement.executeUpdate();

            if (updatedRows == 1) {

                borrowConfirmationTitle.setText(
                        "Request " + decision + " Successfully");

                borrowConfirmationMessage.setText(
                        "Borrow request #" + row.getRequestId()
                        + " has been " + decision.toLowerCase()
                        + ".\n"
                        + row.getFullName()
                        + " • " + row.getItem()
                );

            } else {

                borrowConfirmationTitle.setText(
                        "Request Could Not Be Updated");

                borrowConfirmationMessage.setText(
                        "This request is no longer pending. "
                        + "It may have already been processed."
                );
            }

            borrowConfirmButton.setVisible(false);
            borrowConfirmButton.setManaged(false);
            borrowCancelButton.setText("Close");

            selectedBorrowRequest = null;
            selectedBorrowDecision = null;

            loadDashboard();

        } catch (SQLException e) {

            e.printStackTrace();

            borrowConfirmationTitle.setText(
                    "Unable to Process Request");

            borrowConfirmationMessage.setText(
                    "Something went wrong while processing this request.\n"
                    + e.getMessage()
            );

            borrowConfirmButton.setVisible(false);
            borrowConfirmButton.setManaged(false);
            borrowCancelButton.setText("Close");

            selectedBorrowRequest = null;
            selectedBorrowDecision = null;
        }
    }

    // CLOSE BORROW CONFIRMATION
    @FXML
    private void closeBorrowConfirmation() {

        hideConfirmationDialog(borrowConfirmationPanel, () -> {

            borrowConfirmButton.setText("Confirm");
            borrowConfirmButton.setVisible(true);
            borrowConfirmButton.setManaged(true);
            borrowConfirmButton.setDisable(false);

            borrowCancelButton.setText("Cancel");

            selectedBorrowRequest = null;
            selectedBorrowDecision = null;
        });
    }

    // SET UP EXTENSION REQUEST TABLE
    private void setupExtensionTable() {

        extensionStudentColumn.setCellValueFactory(
                new PropertyValueFactory<>("student"));

        extensionItemColumn.setCellValueFactory(
                new PropertyValueFactory<>("item"));

        extensionDaysColumn.setCellValueFactory(
                new PropertyValueFactory<>("requestedDays"));

        extensionDateColumn.setCellValueFactory(
                new PropertyValueFactory<>("requestDate"));

        extensionStatusColumn.setCellValueFactory(
                new PropertyValueFactory<>("status"));

        extensionActionColumn.setCellFactory(column ->
                new TableCell<ExtensionRow, Void>() {

            private final Button approveButton = new Button("Approve");
            private final Button rejectButton = new Button("Reject");
            private final HBox buttons = new HBox(7);

            {
                approveButton.getStyleClass().add("approve-button");
                rejectButton.getStyleClass().add("reject-button");

                approveButton.setOnAction(event -> {
                    ExtensionRow row = getTableRow().getItem();
                    if (row != null) {
                        processExtensionRequest(row, "Approved");
                    }
                });

                rejectButton.setOnAction(event -> {
                    ExtensionRow row = getTableRow().getItem();
                    if (row != null) {
                        processExtensionRequest(row, "Rejected");
                    }
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {

                super.updateItem(item, empty);

                buttons.getChildren().clear();

                if (empty || getTableRow() == null
                        || getTableRow().getItem() == null) {
                    setGraphic(null);
                    return;
                }

                ExtensionRow row = getTableRow().getItem();

                if ("Pending".equalsIgnoreCase(row.getStatus())) {
                    buttons.getChildren().addAll(
                            approveButton, rejectButton);
                }

                setGraphic(buttons);
            }
        });

        extensionRequestsTable.setItems(extensionList);

        extensionRequestsTable.setColumnResizePolicy(
                TableView.CONSTRAINED_RESIZE_POLICY);
    }

    // SEARCH
    private void setupSearch() {

        filteredBorrowers =
                new FilteredList<>(borrowerList, row -> true);

        searchField.textProperty().addListener(
                (observable, oldValue, newValue) -> {

            String search = newValue == null
                    ? ""
                    : newValue.toLowerCase().trim();

            filteredRequests.setPredicate(row -> {

                if (search.isEmpty()) {
                    return true;
                }

                return row.getBorrower().toLowerCase().contains(search)
                        || row.getItem().toLowerCase().contains(search)
                        || row.getStudentId().toLowerCase().contains(search);
            });

            filteredBorrowers.setPredicate(row -> {

                if (search.isEmpty()) {
                    return true;
                }

                return row.getBorrowerName().toLowerCase().contains(search)
                        || row.getStudentId().toLowerCase().contains(search)
                        || row.getItem().toLowerCase().contains(search);
            });

            displayBorrowerCards();
        });
    }

    // LOAD DASHBOARD
    @FXML
    private void loadDashboard() {

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            String availableSql =
                    "SELECT COALESCE(SUM(available_quantity), 0) AS total "
                  + "FROM items";

            try (PreparedStatement statement =
                         connection.prepareStatement(availableSql);
                 ResultSet result = statement.executeQuery()) {

                if (result.next()) {
                    availableLabel.setText(
                            String.valueOf(result.getInt("total")));
                }
            }

            String borrowedSql =
                    "SELECT COUNT(*) AS total "
                  + "FROM borrow_records "
                  + "WHERE status = 'Borrowed' "
                  + "AND return_date IS NULL";

            borrowedLabel.setText(
                    String.valueOf(getCount(connection, borrowedSql)));

            String overdueSql =
                    "SELECT COUNT(*) AS total "
                  + "FROM borrow_records "
                  + "WHERE status = 'Borrowed' "
                  + "AND return_date IS NULL "
                  + "AND due_date < CURDATE()";

            overdueLabel.setText(
                    String.valueOf(getCount(connection, overdueSql)));

            String reservedSql =
                    "SELECT COUNT(*) AS total "
                  + "FROM borrow_requests "
                  + "WHERE status = 'Reserved'";

            reservedLabel.setText(
                    String.valueOf(getCount(connection, reservedSql)));

            String pendingSql =
                    "SELECT COUNT(*) AS total "
                  + "FROM borrow_requests "
                  + "WHERE status = 'Pending'";

            pendingLabel.setText(
                    String.valueOf(getCount(connection, pendingSql)));

            loadRequests(connection);
            loadExtensionRequests(connection);
            loadActiveBorrowers(connection);

        } catch (SQLException e) {

            e.printStackTrace();

            showAlert(
                    "Unable to load Staff Dashboard data. "
                  + "Please check your database connection.");
        }
    }

    // GET DATABASE COUNT
    private int getCount(Connection connection, String sql)
            throws SQLException {

        try (PreparedStatement statement =
                     connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {

            if (result.next()) {
                return result.getInt("total");
            }
        }

        return 0;
    }

    // LOAD BORROW REQUESTS
    private void loadRequests(Connection connection)
            throws SQLException {

        requestList.clear();

        String sql =
                "SELECT br.request_id, "
              + "u.full_name, u.student_id, u.department, u.block, "
              + "i.item_name, br.due_date, br.status, "
              + "CASE "
              + "WHEN rec.record_id IS NOT NULL "
              + "AND rec.return_date IS NULL "
              + "AND rec.due_date < CURDATE() "
              + "THEN 'Overdue' "
              + "ELSE br.status "
              + "END AS display_status "
              + "FROM borrow_requests br "
              + "JOIN users u ON br.user_id = u.user_id "
              + "JOIN items i ON br.item_id = i.item_id "
              + "LEFT JOIN borrow_records rec "
              + "ON br.request_id = rec.request_id "
              + "WHERE br.status NOT IN "
              + "('Rejected', 'Cancelled', 'Returned') "
              + "ORDER BY br.request_date DESC";

        try (PreparedStatement statement =
                     connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {

            while (result.next()) {

                String dueDate = result.getDate("due_date") == null
                        ? "Not set"
                        : result.getDate("due_date").toString();

                requestList.add(new RequestRow(
                        String.valueOf(result.getInt("request_id")),
                        result.getString("full_name"),
                        result.getString("student_id"),
                        result.getString("department"),
                        result.getString("block"),
                        result.getString("item_name"),
                        dueDate,
                        result.getString("display_status")
                ));
            }
        }
    }

    // LOAD EXTENSION REQUESTS
    private void loadExtensionRequests(Connection connection)
            throws SQLException {

        extensionList.clear();

        String sql =
                "SELECT er.extension_id, er.record_id, er.user_id, "
              + "u.full_name, u.student_id, i.item_name, "
              + "er.requested_days, er.request_date, er.status "
              + "FROM extension_requests er "
              + "JOIN users u ON er.user_id = u.user_id "
              + "JOIN borrow_records br ON er.record_id = br.record_id "
              + "JOIN items i ON br.item_id = i.item_id "
              + "ORDER BY CASE WHEN er.status = 'Pending' "
              + "THEN 0 ELSE 1 END, er.request_date DESC";

        try (PreparedStatement statement =
                     connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {

            while (result.next()) {

                String requestDate =
                        result.getTimestamp("request_date") == null
                        ? "Not available"
                        : result.getTimestamp("request_date").toString();

                extensionList.add(new ExtensionRow(
                        result.getInt("extension_id"),
                        result.getInt("record_id"),
                        result.getInt("user_id"),
                        result.getString("full_name")
                                + " (" + result.getString("student_id") + ")",
                        result.getString("item_name"),
                        result.getInt("requested_days") + " days",
                        requestDate,
                        result.getString("status")
                ));
            }
        }
    }

    // SHOW CENTERED EXTENSION CONFIRMATION
    private void processExtensionRequest(
            ExtensionRow row,
            String decision) {

        if (row == null || confirmationOverlay.isVisible()) {
            return;
        }

        selectedExtensionRequest = row;
        selectedExtensionDecision = decision;

        extensionConfirmationTitle.setText(
                decision + " Extension Request?"
        );

        extensionConfirmationMessage.setText(
                "Student: " + row.getStudent()
                + "\nItem: " + row.getItem()
                + "\nRequested extension: " + row.getRequestedDays()
                + "\n\nAre you sure you want to "
                + decision.toLowerCase()
                + " this request?"
        );

        extensionConfirmButton.setText(
                decision.equals("Approved")
                        ? "Approve Request"
                        : "Reject Request"
        );

        extensionConfirmButton.getStyleClass().remove("reject-button");
        extensionConfirmButton.getStyleClass().remove("approve-button");

        extensionConfirmButton.getStyleClass().add(
                decision.equals("Approved")
                        ? "approve-button"
                        : "reject-button"
        );

        extensionConfirmButton.setDisable(false);
        extensionConfirmButton.setVisible(true);
        extensionConfirmButton.setManaged(true);

        extensionCancelButton.setText("Cancel");

        showConfirmationDialog(extensionConfirmationPanel);
    }

    // CONFIRM EXTENSION REQUEST
    @FXML
    private void confirmExtensionRequest() {

        if (selectedExtensionRequest == null
                || selectedExtensionDecision == null) {
            return;
        }

        ExtensionRow row = selectedExtensionRequest;
        String decision = selectedExtensionDecision;

        extensionConfirmButton.setDisable(true);
        extensionConfirmButton.setText("Processing...");

        String lockExtensionSql =
                "SELECT record_id, user_id, requested_days "
              + "FROM extension_requests "
              + "WHERE extension_id = ? AND status = 'Pending' "
              + "FOR UPDATE";

        String lockRecordSql =
                "SELECT due_date, return_date "
              + "FROM borrow_records "
              + "WHERE record_id = ? AND user_id = ? "
              + "FOR UPDATE";

        String updateRecordSql =
                "UPDATE borrow_records "
              + "SET due_date = DATE_ADD(due_date, INTERVAL ? DAY) "
              + "WHERE record_id = ? AND return_date IS NULL";

        String updateExtensionSql =
                "UPDATE extension_requests "
              + "SET status = ? "
              + "WHERE extension_id = ? AND status = 'Pending'";

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            connection.setAutoCommit(false);

            try {

                int recordId;
                int userId;
                int requestedDays;

                try (PreparedStatement statement =
                             connection.prepareStatement(lockExtensionSql)) {

                    statement.setInt(1, row.getExtensionId());

                    try (ResultSet result = statement.executeQuery()) {

                        if (!result.next()) {
                            throw new SQLException(
                                    "This extension request is no longer pending.");
                        }

                        recordId = result.getInt("record_id");
                        userId = result.getInt("user_id");
                        requestedDays = result.getInt("requested_days");
                    }
                }

                try (PreparedStatement statement =
                             connection.prepareStatement(lockRecordSql)) {

                    statement.setInt(1, recordId);
                    statement.setInt(2, userId);

                    try (ResultSet result = statement.executeQuery()) {

                        if (!result.next()) {
                            throw new SQLException(
                                    "The borrow record could not be found.");
                        }

                        if (result.getDate("return_date") != null) {
                            throw new SQLException(
                                    "This item has already been returned. "
                                    + "The extension cannot be processed.");
                        }

                        if (result.getDate("due_date") == null) {
                            throw new SQLException(
                                    "The borrow record has no due date.");
                        }
                    }
                }

                if ("Approved".equals(decision)) {

                    try (PreparedStatement statement =
                                 connection.prepareStatement(updateRecordSql)) {

                        statement.setInt(1, requestedDays);
                        statement.setInt(2, recordId);

                        if (statement.executeUpdate() != 1) {
                            throw new SQLException(
                                    "Unable to update the borrow record due date.");
                        }
                    }
                }

                try (PreparedStatement statement =
                             connection.prepareStatement(updateExtensionSql)) {

                    statement.setString(1, decision);
                    statement.setInt(2, row.getExtensionId());

                    if (statement.executeUpdate() != 1) {
                        throw new SQLException(
                                "Unable to update the extension request status.");
                    }
                }

                connection.commit();

                extensionConfirmationTitle.setText(
                        "Request " + decision + " Successfully");

                if ("Approved".equals(decision)) {

                    extensionConfirmationMessage.setText(
                            "Extension request #" + row.getExtensionId()
                            + " has been approved.\n"
                            + row.getStudent()
                            + " • " + row.getItem()
                            + "\nDue date extended by "
                            + requestedDays + " days.");

                } else {

                    extensionConfirmationMessage.setText(
                            "Extension request #" + row.getExtensionId()
                            + " has been rejected.\n"
                            + row.getStudent()
                            + " • " + row.getItem());
                }

                extensionConfirmButton.setVisible(false);
                extensionConfirmButton.setManaged(false);
                extensionCancelButton.setText("Close");

                selectedExtensionRequest = null;
                selectedExtensionDecision = null;

                loadDashboard();

            } catch (SQLException e) {

                connection.rollback();
                throw e;

            } finally {
                connection.setAutoCommit(true);
            }

        } catch (SQLException e) {

            e.printStackTrace();

            extensionConfirmationTitle.setText(
                    "Unable to Process Request");

            extensionConfirmationMessage.setText(
                    "Something went wrong while processing this extension request.\n"
                    + e.getMessage());

            extensionConfirmButton.setVisible(false);
            extensionConfirmButton.setManaged(false);
            extensionCancelButton.setText("Close");

            selectedExtensionRequest = null;
            selectedExtensionDecision = null;
        }
    }

    // CLOSE EXTENSION CONFIRMATION
    @FXML
    private void closeExtensionConfirmation() {

        hideConfirmationDialog(extensionConfirmationPanel, () -> {

            extensionConfirmButton.setText("Confirm");
            extensionConfirmButton.setVisible(true);
            extensionConfirmButton.setManaged(true);
            extensionConfirmButton.setDisable(false);

            extensionCancelButton.setText("Cancel");

            selectedExtensionRequest = null;
            selectedExtensionDecision = null;
        });
    }

    // SHOW CENTERED CONFIRMATION DIALOG
    private void showConfirmationDialog(VBox panel) {

        borrowConfirmationPanel.setVisible(false);
        borrowConfirmationPanel.setManaged(false);

        extensionConfirmationPanel.setVisible(false);
        extensionConfirmationPanel.setManaged(false);

        panel.setManaged(true);
        panel.setVisible(true);

        confirmationOverlay.setManaged(true);
        confirmationOverlay.setVisible(true);
        confirmationOverlay.setOpacity(0);

        panel.setOpacity(0);
        panel.setScaleX(0.90);
        panel.setScaleY(0.90);
        panel.setTranslateY(15);

        FadeTransition overlayFade = new FadeTransition(
                Duration.millis(220), confirmationOverlay);

        overlayFade.setFromValue(0);
        overlayFade.setToValue(1);

        FadeTransition fade = new FadeTransition(
                Duration.millis(250), panel);

        fade.setFromValue(0);
        fade.setToValue(1);

        ScaleTransition scale = new ScaleTransition(
                Duration.millis(250), panel);

        scale.setFromX(0.90);
        scale.setFromY(0.90);
        scale.setToX(1);
        scale.setToY(1);

        TranslateTransition slide = new TranslateTransition(
                Duration.millis(250), panel);

        slide.setFromY(15);
        slide.setToY(0);

        overlayFade.play();
        fade.play();
        scale.play();
        slide.play();
    }

    // HIDE CENTERED CONFIRMATION DIALOG
    private void hideConfirmationDialog(
            VBox panel,
            Runnable afterClose) {

        if (!confirmationOverlay.isVisible()) {
            return;
        }

        FadeTransition fade = new FadeTransition(
                Duration.millis(180), confirmationOverlay);

        fade.setFromValue(confirmationOverlay.getOpacity());
        fade.setToValue(0);

        ScaleTransition scale = new ScaleTransition(
                Duration.millis(180), panel);

        scale.setFromX(panel.getScaleX());
        scale.setFromY(panel.getScaleY());
        scale.setToX(0.90);
        scale.setToY(0.90);

        TranslateTransition slide = new TranslateTransition(
                Duration.millis(180), panel);

        slide.setFromY(panel.getTranslateY());
        slide.setToY(10);

        fade.setOnFinished(event -> {

            panel.setVisible(false);
            panel.setManaged(false);

            confirmationOverlay.setVisible(false);
            confirmationOverlay.setManaged(false);

            confirmationOverlay.setOpacity(1);

            panel.setOpacity(1);
            panel.setScaleX(1);
            panel.setScaleY(1);
            panel.setTranslateY(0);

            if (afterClose != null) {
                afterClose.run();
            }
        });

        fade.play();
        scale.play();
        slide.play();
    }

    // LOAD ACTIVE BORROWERS
    private void loadActiveBorrowers(Connection connection)
            throws SQLException {

        borrowerList.clear();

        String sql =
                "SELECT br.record_id, u.full_name, u.student_id, "
              + "u.department, u.block, i.item_name, "
              + "br.due_date, "
              + "DATEDIFF(br.due_date, CURDATE()) AS days_left "
              + "FROM borrow_records br "
              + "JOIN users u ON br.user_id = u.user_id "
              + "JOIN items i ON br.item_id = i.item_id "
              + "WHERE br.status = 'Borrowed' "
              + "AND br.return_date IS NULL "
              + "ORDER BY br.due_date ASC";

        try (PreparedStatement statement =
                     connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {

            while (result.next()) {

                int daysLeft = result.getInt("days_left");

                String status = daysLeft < 0
                        ? "Overdue • " + Math.abs(daysLeft) + "d late"
                        : "Active • " + daysLeft + "d left";

                String dueDate = result.getDate("due_date") == null
                        ? "Not set"
                        : result.getDate("due_date").toString();

                borrowerList.add(new BorrowerRow(
                        result.getInt("record_id"),
                        result.getString("full_name"),
                        result.getString("student_id"),
                        result.getString("department"),
                        result.getString("block"),
                        result.getString("item_name"),
                        dueDate,
                        status
                ));
            }
        }

        displayBorrowerCards();
    }

    // DISPLAY BORROWER CARDS
    private void displayBorrowerCards() {

        activeBorrowersContainer.getChildren().clear();

        if (filteredBorrowers == null || filteredBorrowers.isEmpty()) {

            borrowerEmptyLabel.setVisible(true);
            borrowerEmptyLabel.setManaged(true);

            return;
        }

        borrowerEmptyLabel.setVisible(false);
        borrowerEmptyLabel.setManaged(false);

        for (BorrowerRow row : filteredBorrowers) {

            VBox card = new VBox(12);
            card.getStyleClass().add("borrower-card");

            boolean isOverdue =
                    row.getStatus().startsWith("Overdue");

            if (isOverdue) {
                card.getStyleClass().add("borrower-card-overdue");
            }

            HBox topRow = new HBox(8);
            topRow.setAlignment(Pos.CENTER_LEFT);

            VBox borrowerInfo = new VBox(4);
            borrowerInfo.setMaxWidth(Double.MAX_VALUE);

            HBox.setHgrow(borrowerInfo, Priority.ALWAYS);

            Label nameLabel = new Label(row.getBorrowerName());
            nameLabel.getStyleClass().add("borrower-card-name");

            Label detailsLabel = new Label(
                    row.getDepartment() + " • "
                    + row.getBlock() + " • "
                    + row.getStudentId());

            detailsLabel.getStyleClass().add("borrower-card-details");
            detailsLabel.setWrapText(true);

            borrowerInfo.getChildren().addAll(nameLabel, detailsLabel);

            Label statusLabel = new Label(row.getStatus());

            statusLabel.getStyleClass().add("borrower-card-status");
            statusLabel.getStyleClass().add(
                    isOverdue
                            ? "borrower-status-overdue"
                            : "borrower-status-active");

            topRow.getChildren().addAll(borrowerInfo, statusLabel);

            Label itemLabel = new Label("Holding: " + row.getItem());
            itemLabel.getStyleClass().add("borrower-card-item");
            itemLabel.setWrapText(true);

            Label recordLabel = new Label(
                    "Record #" + row.getRecordId()
                    + " • Due: " + row.getDueDate());

            recordLabel.getStyleClass().add("borrower-card-details");

            Button inspectButton = new Button("Inspect Profile");
            inspectButton.getStyleClass().add("inspect-button");
            inspectButton.setOnAction(event -> inspectBorrower(row));

            Button returnButton = new Button("Return");
            returnButton.getStyleClass().add("return-button");
            returnButton.setOnAction(event -> showBorrowersReturns());

            HBox buttonRow = new HBox(8);
            buttonRow.getChildren().addAll(inspectButton, returnButton);

            card.getChildren().addAll(
                    topRow, itemLabel, recordLabel, buttonRow);

            activeBorrowersContainer.getChildren().add(card);
        }
    }

    // INSPECT BORROWER
    private void inspectBorrower(BorrowerRow row) {

        Alert alert = new Alert(Alert.AlertType.INFORMATION);

        alert.setTitle("Borrower Information");
        alert.setHeaderText(row.getBorrowerName());

        alert.setContentText(
                "Student ID: " + row.getStudentId()
                + "\nDepartment: " + row.getDepartment()
                + "\nBlock: " + row.getBlock()
                + "\nBorrowed Item: " + row.getItem()
                + "\nRecord ID: " + row.getRecordId()
                + "\nDue Date: " + row.getDueDate()
                + "\nStatus: " + row.getStatus());

        alert.showAndWait();
    }

    // SIDEBAR NAVIGATION
    @FXML
    private void showDashboard() {
        loadDashboard();
    }

    @FXML
    private void showItems() {
        openPage("staff-items");
    }

    @FXML
    private void showRequests() {
        openPage("staff-requests");
    }

    @FXML
    private void showBorrowersReturns() {
        openPage("staff-borrowers-returns");
    }

    @FXML
    private void showLiabilities() {
        openPage("staff-liabilities");
    }

    // LOG OUT
    @FXML
    private void logout() {

        try {
            App.setRoot("secondary");
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Unable to return to the login page.");
        }
    }

    // OPEN OTHER PAGES
    private void openPage(String page) {

        try {
            App.setRoot(page);
        } catch (Exception e) {
            e.printStackTrace();
            showAlert(
                    "Unable to open " + page + ".fxml\n"
                    + e.getMessage());
        }
    }

    // ALERT
    private void showAlert(String message) {

        Alert alert = new Alert(Alert.AlertType.INFORMATION);

        alert.setTitle("HiramMate Staff Portal");
        alert.setHeaderText(null);
        alert.setContentText(message);

        alert.showAndWait();
    }

    // EXTENSION REQUEST ROW
    public static class ExtensionRow {

        private final int extensionId;
        private final int recordId;
        private final int userId;
        private final String student;
        private final String item;
        private final String requestedDays;
        private final String requestDate;
        private final String status;

        public ExtensionRow(
                int extensionId,
                int recordId,
                int userId,
                String student,
                String item,
                String requestedDays,
                String requestDate,
                String status) {

            this.extensionId = extensionId;
            this.recordId = recordId;
            this.userId = userId;
            this.student = student;
            this.item = item;
            this.requestedDays = requestedDays;
            this.requestDate = requestDate;
            this.status = status;
        }

        public int getExtensionId() { return extensionId; }
        public int getRecordId() { return recordId; }
        public int getUserId() { return userId; }
        public String getStudent() { return student; }
        public String getItem() { return item; }
        public String getRequestedDays() { return requestedDays; }
        public String getRequestDate() { return requestDate; }
        public String getStatus() { return status; }
    }

    // BORROW REQUEST ROW
    public static class RequestRow {

        private final String requestId;
        private final String fullName;
        private final String studentId;
        private final String department;
        private final String block;
        private final String item;
        private final String dueDate;
        private final String status;

        public RequestRow(
                String requestId,
                String fullName,
                String studentId,
                String department,
                String block,
                String item,
                String dueDate,
                String status) {

            this.requestId = requestId;
            this.fullName = fullName;
            this.studentId = studentId;
            this.department = department;
            this.block = block;
            this.item = item;
            this.dueDate = dueDate;
            this.status = status;
        }

        public String getRequestId() { return requestId; }

        public String getBorrower() {
            return fullName + "\n"
                    + department + " • "
                    + block + " • "
                    + studentId;
        }

        public String getFullName() { return fullName; }
        public String getStudentId() { return studentId; }
        public String getDepartment() { return department; }
        public String getBlock() { return block; }
        public String getItem() { return item; }
        public String getDueDate() { return dueDate; }
        public String getStatus() { return status; }
    }

    // BORROWER ROW
    public static class BorrowerRow {

        private final int recordId;
        private final String borrowerName;
        private final String studentId;
        private final String department;
        private final String block;
        private final String item;
        private final String dueDate;
        private final String status;

        public BorrowerRow(
                int recordId,
                String borrowerName,
                String studentId,
                String department,
                String block,
                String item,
                String dueDate,
                String status) {

            this.recordId = recordId;
            this.borrowerName = borrowerName;
            this.studentId = studentId;
            this.department = department;
            this.block = block;
            this.item = item;
            this.dueDate = dueDate;
            this.status = status;
        }

        public int getRecordId() { return recordId; }
        public String getBorrowerName() { return borrowerName; }
        public String getStudentId() { return studentId; }
        public String getDepartment() { return department; }
        public String getBlock() { return block; }
        public String getItem() { return item; }
        public String getDueDate() { return dueDate; }
        public String getStatus() { return status; }
    }
}
