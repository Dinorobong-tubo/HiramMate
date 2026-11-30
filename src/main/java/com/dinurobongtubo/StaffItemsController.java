package com.dinurobongtubo;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Locale;

import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.animation.TranslateTransition;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.VBox;
import javafx.stage.Popup;
import javafx.stage.Window;
import javafx.util.Duration;

public class StaffItemsController {

    @FXML private Label staffNameLabel;
    @FXML private Label staffIdLabel;
    @FXML private Label itemCountLabel;

    @FXML private TextField searchField;
    @FXML private ComboBox<String> categoryFilter;

    @FXML private TableView<ItemRow> itemsTable;

    @FXML private TableColumn<ItemRow, String> itemCodeColumn;
    @FXML private TableColumn<ItemRow, String> itemNameColumn;
    @FXML private TableColumn<ItemRow, String> categoryColumn;
    @FXML private TableColumn<ItemRow, String> conditionColumn;
    @FXML private TableColumn<ItemRow, Integer> totalColumn;
    @FXML private TableColumn<ItemRow, Integer> availableColumn;
    @FXML private TableColumn<ItemRow, String> locationColumn;
    @FXML private TableColumn<ItemRow, String> statusColumn;

    // Main page scroll
    @FXML private ScrollPane mainScroll;

    // Add / Update form
    @FXML private VBox itemFormPanel;
    @FXML private Label itemFormTitle;
    @FXML private Label itemFormSubtitle;
    @FXML private Label itemFormMessage;

    @FXML private TextField itemNameField;
    @FXML private ComboBox<String> itemCategoryBox;
    @FXML private TextArea itemDescriptionField;
    @FXML private TextField itemLocationField;
    @FXML private ComboBox<String> itemConditionBox;
    @FXML private TextField totalQuantityField;
    @FXML private TextField availableQuantityField;

    // Inline warning panel
    @FXML private VBox actionMessagePanel;
    @FXML private Label actionMessageLabel;

    // Inline remove confirmation panel
    @FXML private VBox removeConfirmPanel;
    @FXML private Label removeConfirmTitle;
    @FXML private Label removeConfirmMessage;

    // Notification
    private Popup notificationPopup;
    private PauseTransition notificationTimer;

    private final ObservableList<ItemRow> itemList =
            FXCollections.observableArrayList();

    private ItemRow selectedItemForEditing;
    private ItemRow selectedItemForRemoval;

    private boolean editingItem = false;

    @FXML
    public void initialize() {

        if (StaffSession.fullName != null) {
            staffNameLabel.setText(StaffSession.fullName);
        }

        if (StaffSession.studentId != null) {
            staffIdLabel.setText(StaffSession.studentId);
        }

        setupTable();

        categoryFilter.setItems(
                FXCollections.observableArrayList("All Categories")
        );
        categoryFilter.setValue("All Categories");

        itemCategoryBox.setItems(
                FXCollections.observableArrayList(
                        "Electronics",
                        "Lab Gear",
                        "Sports",
                        "Audio/Visual",
                        "School Supplies",
                        "Other"
                )
        );

        itemCategoryBox.setEditable(true);

        itemConditionBox.setItems(
                FXCollections.observableArrayList(
                        "Good",
                        "Fair",
                        "Damaged",
                        "Maintenance"
                )
        );

        itemConditionBox.setValue("Good");

        // Hide all inline panels when the page first loads.
        itemFormPanel.setVisible(false);
        itemFormPanel.setManaged(false);

        actionMessagePanel.setVisible(false);
        actionMessagePanel.setManaged(false);

        removeConfirmPanel.setVisible(false);
        removeConfirmPanel.setManaged(false);

        itemFormMessage.setVisible(false);
        itemFormMessage.setManaged(false);

        loadCategories();

        searchField.textProperty().addListener(
                (observable, oldValue, newValue) -> loadItems()
        );

        categoryFilter.setOnAction(event -> loadItems());

        loadItems();
    }

    // ==========================================
    // TABLE SETUP
    // ==========================================

    private void setupTable() {

        itemCodeColumn.setCellValueFactory(
                new PropertyValueFactory<>("itemCode"));

        itemNameColumn.setCellValueFactory(
                new PropertyValueFactory<>("itemName"));

        categoryColumn.setCellValueFactory(
                new PropertyValueFactory<>("category"));

        conditionColumn.setCellValueFactory(
                new PropertyValueFactory<>("condition"));

        totalColumn.setCellValueFactory(
                new PropertyValueFactory<>("totalQuantity"));

        availableColumn.setCellValueFactory(
                new PropertyValueFactory<>("availableQuantity"));

        locationColumn.setCellValueFactory(
                new PropertyValueFactory<>("pickupLocation"));

        statusColumn.setCellValueFactory(
                new PropertyValueFactory<>("status"));

        itemsTable.setItems(itemList);
    }

    // ==========================================
    // LOAD CATEGORIES
    // ==========================================

    private void loadCategories() {

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            String sql =
                    "SELECT DISTINCT category FROM items "
                  + "WHERE category IS NOT NULL "
                  + "ORDER BY category";

            try (PreparedStatement statement =
                         connection.prepareStatement(sql);
                 ResultSet result = statement.executeQuery()) {

                while (result.next()) {

                    String category = result.getString("category");

                    if (!categoryFilter.getItems().contains(category)) {
                        categoryFilter.getItems().add(category);
                    }

                    if (!itemCategoryBox.getItems().contains(category)) {
                        itemCategoryBox.getItems().add(category);
                    }
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
            showAlert("Unable to load item categories.");
        }
    }

    // ==========================================
    // LOAD INVENTORY ITEMS
    // ==========================================

    @FXML
    private void loadItems() {

        itemList.clear();

        String search = searchField.getText() == null
                ? ""
                : searchField.getText().trim();

        String selectedCategory = categoryFilter.getValue();

        if (selectedCategory == null) {
            selectedCategory = "All Categories";
        }

        String sql =
                "SELECT item_id, item_code, item_name, category, "
              + "description, pickup_location, total_quantity, "
              + "available_quantity, item_condition "
              + "FROM items "
              + "WHERE (? = '' OR item_code LIKE ? "
              + "OR item_name LIKE ? OR category LIKE ?) "
              + "AND (? = 'All Categories' OR category = ?) "
              + "ORDER BY item_id DESC";

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            String searchPattern = "%" + search + "%";

            statement.setString(1, search);
            statement.setString(2, searchPattern);
            statement.setString(3, searchPattern);
            statement.setString(4, searchPattern);
            statement.setString(5, selectedCategory);
            statement.setString(6, selectedCategory);

            try (ResultSet result = statement.executeQuery()) {

                while (result.next()) {

                    int total = result.getInt("total_quantity");
                    int available = result.getInt("available_quantity");

                    String condition =
                            result.getString("item_condition");

                    if (condition == null || condition.isBlank()) {
                        condition = "Good";
                    }

                    String status = determineStatus(
                            condition, total, available
                    );

                    itemList.add(new ItemRow(
                            result.getInt("item_id"),
                            result.getString("item_code"),
                            result.getString("item_name"),
                            result.getString("category"),
                            condition,
                            total,
                            available,
                            result.getString("pickup_location"),
                            status
                    ));
                }
            }

            itemCountLabel.setText(
                    itemList.size() + " item(s) found"
            );

        } catch (SQLException e) {
            e.printStackTrace();
            showAlert("Unable to load inventory items.");
        }
    }

    private String determineStatus(
            String condition, int total, int available) {

        if ("Maintenance".equalsIgnoreCase(condition)
                || "Damaged".equalsIgnoreCase(condition)) {
            return "Maintenance";
        }

        if (available <= 0) {
            return "Out of Stock";
        }

        if (available < total) {
            return "Partially Borrowed";
        }

        return "Available";
    }

    // ==========================================
    // ADD ITEM
    // ==========================================

    @FXML
    private void addItem() {

        closeActionMessageImmediately();
        closeRemoveConfirmationImmediately();

        editingItem = false;
        selectedItemForEditing = null;

        clearItemForm();

        itemFormTitle.setText("Add New Item");
        itemFormSubtitle.setText(
                "Fill in the details below to add an item to your inventory."
        );

        showItemForm();
    }

    // ==========================================
    // UPDATE ITEM
    // ==========================================

    @FXML
    private void editItem() {

        ItemRow selected = itemsTable.getSelectionModel()
                .getSelectedItem();

        if (selected == null) {
            showInlineActionMessage(
                    "Please select an item from the inventory table before updating."
            );
            return;
        }

        closeActionMessageImmediately();
        closeRemoveConfirmationImmediately();

        editingItem = true;
        selectedItemForEditing = selected;

        clearItemForm();

        itemFormTitle.setText("Update Item");
        itemFormSubtitle.setText(
                "Edit the information of the selected inventory item."
        );

        itemNameField.setText(selected.getItemName());

        itemCategoryBox.setValue(selected.getCategory());
        itemCategoryBox.getEditor().setText(selected.getCategory());

        itemDescriptionField.setText(
                getItemDescription(selected.getItemId())
        );

        itemLocationField.setText(selected.getPickupLocation());
        itemConditionBox.setValue(selected.getCondition());

        totalQuantityField.setText(
                String.valueOf(selected.getTotalQuantity())
        );

        availableQuantityField.setText(
                String.valueOf(selected.getAvailableQuantity())
        );

        showItemForm();
    }

    // ==========================================
    // SHOW AND CLOSE ADD / UPDATE FORM
    // ==========================================

    private void showItemForm() {

        itemFormPanel.setManaged(true);
        itemFormPanel.setVisible(true);

        itemFormPanel.setOpacity(0);
        itemFormPanel.setTranslateY(-20);

        FadeTransition fade = new FadeTransition(
                Duration.millis(250), itemFormPanel
        );
        fade.setFromValue(0);
        fade.setToValue(1);

        TranslateTransition slide = new TranslateTransition(
                Duration.millis(250), itemFormPanel
        );
        slide.setFromY(-20);
        slide.setToY(0);

        fade.play();
        slide.play();

        Platform.runLater(() -> mainScroll.setVvalue(0));
    }

    @FXML
    private void closeItemForm() {

        FadeTransition fade = new FadeTransition(
                Duration.millis(200), itemFormPanel
        );

        TranslateTransition slide = new TranslateTransition(
                Duration.millis(200), itemFormPanel
        );

        fade.setFromValue(1);
        fade.setToValue(0);

        slide.setFromY(0);
        slide.setToY(-15);

        fade.setOnFinished(event -> {
            itemFormPanel.setVisible(false);
            itemFormPanel.setManaged(false);
            itemFormPanel.setOpacity(1);
            itemFormPanel.setTranslateY(0);

            clearItemForm();

            editingItem = false;
            selectedItemForEditing = null;
        });

        fade.play();
        slide.play();
    }

    private void clearItemForm() {

        itemNameField.clear();

        itemCategoryBox.setValue(null);
        itemCategoryBox.getEditor().clear();

        itemDescriptionField.clear();
        itemLocationField.clear();

        itemConditionBox.setValue("Good");

        totalQuantityField.setText("1");
        availableQuantityField.setText("1");

        itemFormMessage.setText("");
        itemFormMessage.setVisible(false);
        itemFormMessage.setManaged(false);
    }

    private void showItemFormMessage(String message) {

        itemFormMessage.setText(message);
        itemFormMessage.setVisible(true);
        itemFormMessage.setManaged(true);
    }

    // ==========================================
    // INLINE ACTION WARNING
    // ==========================================

    private void showInlineActionMessage(String message) {

        closeRemoveConfirmationImmediately();

        actionMessageLabel.setText(message);

        actionMessagePanel.setManaged(true);
        actionMessagePanel.setVisible(true);
        actionMessagePanel.setOpacity(0);
        actionMessagePanel.setTranslateY(-15);

        FadeTransition fade = new FadeTransition(
                Duration.millis(250), actionMessagePanel
        );

        fade.setFromValue(0);
        fade.setToValue(1);

        TranslateTransition slide = new TranslateTransition(
                Duration.millis(250), actionMessagePanel
        );

        slide.setFromY(-15);
        slide.setToY(0);

        fade.play();
        slide.play();

        Platform.runLater(() -> mainScroll.setVvalue(0));
    }

    @FXML
    private void closeActionMessage() {

        FadeTransition fade = new FadeTransition(
                Duration.millis(200), actionMessagePanel
        );

        TranslateTransition slide = new TranslateTransition(
                Duration.millis(200), actionMessagePanel
        );

        fade.setFromValue(1);
        fade.setToValue(0);

        slide.setFromY(0);
        slide.setToY(-15);

        fade.setOnFinished(event -> {
            actionMessagePanel.setVisible(false);
            actionMessagePanel.setManaged(false);
            actionMessagePanel.setOpacity(1);
            actionMessagePanel.setTranslateY(0);
        });

        fade.play();
        slide.play();
    }

    private void closeActionMessageImmediately() {

        actionMessagePanel.setVisible(false);
        actionMessagePanel.setManaged(false);
        actionMessagePanel.setOpacity(1);
        actionMessagePanel.setTranslateY(0);
    }

    // ==========================================
    // SAVE ITEM FORM
    // ==========================================

    @FXML
    private void saveItemForm() {

        String name = itemNameField.getText() == null
                ? ""
                : itemNameField.getText().trim();

        String category = itemCategoryBox.isEditable()
                ? itemCategoryBox.getEditor().getText().trim()
                : itemCategoryBox.getValue();

        String description = itemDescriptionField.getText() == null
                ? ""
                : itemDescriptionField.getText().trim();

        String location = itemLocationField.getText() == null
                ? ""
                : itemLocationField.getText().trim();

        String condition = itemConditionBox.getValue();

        if (name.isEmpty()) {
            showItemFormMessage("Please enter an item name.");
            return;
        }

        if (category == null || category.isBlank()) {
            showItemFormMessage("Please select or enter a category.");
            return;
        }

        if (location.isEmpty()) {
            showItemFormMessage("Please enter a pickup location.");
            return;
        }

        if (condition == null || condition.isBlank()) {
            showItemFormMessage("Please select an item condition.");
            return;
        }

        int total;
        int available;

        try {
            total = Integer.parseInt(totalQuantityField.getText().trim());
            available = Integer.parseInt(
                    availableQuantityField.getText().trim()
            );

            if (total < 1) {
                showItemFormMessage(
                        "Total quantity must be at least 1."
                );
                return;
            }

            if (available < 0 || available > total) {
                showItemFormMessage(
                        "Available quantity must be between 0 and the total quantity."
                );
                return;
            }

        } catch (NumberFormatException e) {
            showItemFormMessage(
                    "Please enter valid whole numbers for quantities."
            );
            return;
        }

        ItemForm form = new ItemForm(
                name,
                category,
                description,
                location,
                condition,
                total,
                available
        );

        if (editingItem && selectedItemForEditing != null) {
            updateItem(selectedItemForEditing.getItemId(), form);
        } else {
            insertItem(form);
        }
    }

    private String getItemDescription(int itemId) {

        String sql =
                "SELECT description FROM items WHERE item_id = ?";

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setInt(1, itemId);

            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    String description = result.getString("description");
                    return description == null ? "" : description;
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return "";
    }

    // ==========================================
    // INSERT ITEM
    // ==========================================

    private void insertItem(ItemForm form) {

        String sql =
                "INSERT INTO items "
              + "(item_code, item_name, category, description, "
              + "pickup_location, total_quantity, available_quantity, "
              + "item_condition) "
              + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            String itemCode = generateItemCode(connection);

            try (PreparedStatement statement =
                         connection.prepareStatement(sql)) {

                statement.setString(1, itemCode);
                statement.setString(2, form.name);
                statement.setString(3, form.category);
                statement.setString(4, form.description);
                statement.setString(5, form.location);
                statement.setInt(6, form.total);
                statement.setInt(7, form.available);
                statement.setString(8, form.condition);

                statement.executeUpdate();
            }

            closeItemForm();

            loadCategories();
            loadItems();

            showAlert("Item " + itemCode + " was added successfully.");

        } catch (SQLException e) {
            e.printStackTrace();
            showItemFormMessage(
                    "Unable to add item. Please check the database."
            );
        }
    }

    private String generateItemCode(Connection connection)
            throws SQLException {

        int nextNumber = 1;

        String sql =
                "SELECT COALESCE(MAX(item_id), 0) + 1 AS next_id FROM items";

        try (PreparedStatement statement =
                     connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {

            if (result.next()) {
                nextNumber = result.getInt("next_id");
            }
        }

        String candidate;

        while (true) {

            candidate = String.format(
                    Locale.ROOT, "ITM-%02d", nextNumber
            );

            String checkSql =
                    "SELECT COUNT(*) FROM items WHERE item_code = ?";

            try (PreparedStatement statement =
                         connection.prepareStatement(checkSql)) {

                statement.setString(1, candidate);

                try (ResultSet result = statement.executeQuery()) {

                    if (result.next() && result.getInt(1) == 0) {
                        return candidate;
                    }
                }
            }

            nextNumber++;
        }
    }

    // ==========================================
    // UPDATE ITEM IN DATABASE
    // ==========================================

    private void updateItem(int itemId, ItemForm form) {

        String sql =
                "UPDATE items SET item_name = ?, category = ?, "
              + "description = ?, pickup_location = ?, "
              + "item_condition = ?, total_quantity = ?, "
              + "available_quantity = ? "
              + "WHERE item_id = ?";

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, form.name);
            statement.setString(2, form.category);
            statement.setString(3, form.description);
            statement.setString(4, form.location);
            statement.setString(5, form.condition);
            statement.setInt(6, form.total);
            statement.setInt(7, form.available);
            statement.setInt(8, itemId);

            statement.executeUpdate();

            closeItemForm();

            loadCategories();
            loadItems();

            showAlert("Item details updated successfully.");

        } catch (SQLException e) {
            e.printStackTrace();
            showItemFormMessage("Unable to update item.");
        }
    }

    // ==========================================
    // REMOVE ITEM - SHOW SLIDING CONFIRMATION
    // ==========================================

    @FXML
    private void removeItem() {

        ItemRow selected = itemsTable.getSelectionModel()
                .getSelectedItem();

        if (selected == null) {
            showInlineActionMessage(
                    "Please select an item from the inventory table before removing it."
            );
            return;
        }

        closeActionMessageImmediately();
        closeItemFormImmediately();

        selectedItemForRemoval = selected;

        removeConfirmTitle.setText(
                "Remove " + selected.getItemName() + "?"
        );

        removeConfirmMessage.setText(
                "Are you sure you want to remove this item from the inventory? "
              + "The system will check whether it has existing borrowing records."
        );

        removeConfirmPanel.setManaged(true);
        removeConfirmPanel.setVisible(true);
        removeConfirmPanel.setOpacity(0);
        removeConfirmPanel.setTranslateY(-15);

        FadeTransition fade = new FadeTransition(
                Duration.millis(250), removeConfirmPanel
        );

        fade.setFromValue(0);
        fade.setToValue(1);

        TranslateTransition slide = new TranslateTransition(
                Duration.millis(250), removeConfirmPanel
        );

        slide.setFromY(-15);
        slide.setToY(0);

        fade.play();
        slide.play();

        Platform.runLater(() -> mainScroll.setVvalue(0));
    }

    // ==========================================
    // CLOSE REMOVE CONFIRMATION
    // ==========================================

    @FXML
    private void closeRemoveConfirmation() {

        FadeTransition fade = new FadeTransition(
                Duration.millis(200), removeConfirmPanel
        );

        TranslateTransition slide = new TranslateTransition(
                Duration.millis(200), removeConfirmPanel
        );

        fade.setFromValue(1);
        fade.setToValue(0);

        slide.setFromY(0);
        slide.setToY(-15);

        fade.setOnFinished(event -> {
            removeConfirmPanel.setVisible(false);
            removeConfirmPanel.setManaged(false);
            removeConfirmPanel.setOpacity(1);
            removeConfirmPanel.setTranslateY(0);
            selectedItemForRemoval = null;
        });

        fade.play();
        slide.play();
    }

    private void closeRemoveConfirmationImmediately() {

        removeConfirmPanel.setVisible(false);
        removeConfirmPanel.setManaged(false);
        removeConfirmPanel.setOpacity(1);
        removeConfirmPanel.setTranslateY(0);
        selectedItemForRemoval = null;
    }

    private void closeItemFormImmediately() {

        itemFormPanel.setVisible(false);
        itemFormPanel.setManaged(false);
        itemFormPanel.setOpacity(1);
        itemFormPanel.setTranslateY(0);

        clearItemForm();

        editingItem = false;
        selectedItemForEditing = null;
    }

    // ==========================================
    // CONFIRM REMOVE ITEM
    // ==========================================

    @FXML
    private void confirmRemoveItem() {

        if (selectedItemForRemoval == null) {
            return;
        }

        int itemId = selectedItemForRemoval.getItemId();

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            if (hasExistingRecords(connection, itemId)) {

                removeConfirmMessage.setText(
                        "This item cannot be removed because it is already "
                      + "connected to borrowing requests, borrowing records, "
                      + "or liabilities."
                );

                return;
            }

            String sql = "DELETE FROM items WHERE item_id = ?";

            int affectedRows;

            try (PreparedStatement statement =
                         connection.prepareStatement(sql)) {

                statement.setInt(1, itemId);
                affectedRows = statement.executeUpdate();
            }

            if (affectedRows > 0) {

                closeRemoveConfirmation();
                loadCategories();
                loadItems();

                showAlert("Item removed successfully.");

            } else {

                removeConfirmMessage.setText(
                        "The item could not be found. Please refresh the inventory."
                );
            }

        } catch (SQLException e) {
            e.printStackTrace();

            removeConfirmMessage.setText(
                    "Unable to remove this item. Please check the database."
            );
        }
    }

    // ==========================================
    // CHECK EXISTING BORROWING / LIABILITY RECORDS
    // ==========================================

    private boolean hasExistingRecords(
            Connection connection, int itemId) throws SQLException {

        String sql =
                "SELECT "
              + "(SELECT COUNT(*) FROM borrow_requests WHERE item_id = ?) "
              + "+ (SELECT COUNT(*) FROM borrow_records WHERE item_id = ?) "
              + "+ (SELECT COUNT(*) FROM liabilities WHERE item_id = ?) "
              + "AS total";

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setInt(1, itemId);
            statement.setInt(2, itemId);
            statement.setInt(3, itemId);

            try (ResultSet result = statement.executeQuery()) {

                if (result.next()) {
                    return result.getInt("total") > 0;
                }
            }
        }

        return false;
    }

    // ==========================================
    // REFRESH AND NAVIGATION
    // ==========================================

    @FXML
    private void refreshItems() {
        loadCategories();
        loadItems();
    }

    @FXML
    private void showDashboard() {
        openPage("staff-dashboard");
    }

    @FXML
    private void showItems() {
        loadItems();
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

    @FXML
    private void logout() {

        try {
            StaffSession.fullName = null;
            StaffSession.studentId = null;
            App.setRoot("secondary");

        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Unable to return to login page.");
        }
    }

    private void openPage(String page) {

        try {
            App.setRoot(page);

        } catch (Exception e) {
            e.printStackTrace();
            showAlert("This Staff page has not been created yet.");
        }
    }

    // ==========================================
    // TOP-CENTER NOTIFICATION
    // ==========================================

    private void showAlert(String message) {
        showNotification(message);
    }

    private void showNotification(String message) {

        // Close the previous notification if one is still visible.
        if (notificationTimer != null) {
            notificationTimer.stop();
        }

        if (notificationPopup != null) {
            notificationPopup.hide();
            notificationPopup = null;
        }

        Window window = mainScroll.getScene().getWindow();

        if (window == null) {
            return;
        }

        Label notificationLabel = new Label(message);

        notificationLabel.setWrapText(true);
        notificationLabel.setMaxWidth(400);
        notificationLabel.setStyle(
                "-fx-text-fill: white;"
              + "-fx-font-size: 13px;"
              + "-fx-font-weight: bold;"
              + "-fx-alignment: center;"
        );

        VBox notificationBox = new VBox(notificationLabel);

        notificationBox.setAlignment(Pos.CENTER);
        notificationBox.setPadding(
                new Insets(14, 22, 14, 22)
        );
        notificationBox.setPrefWidth(380);
        notificationBox.setMaxWidth(440);

        notificationBox.setStyle(
                "-fx-background-color: #B51F36;"
              + "-fx-background-radius: 10;"
              + "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.25), 12, 0, 0, 4);"
        );

        Popup popup = new Popup();
        popup.setAutoHide(false);
        popup.getContent().add(notificationBox);

        notificationPopup = popup;

        double x = window.getX()
                + (window.getWidth() - 380) / 2;

        double y = window.getY() + 45;

        popup.show(window, x, y);

        notificationBox.setOpacity(0);
        notificationBox.setTranslateY(-10);

        FadeTransition fadeIn = new FadeTransition(
                Duration.millis(250), notificationBox
        );

        fadeIn.setFromValue(0);
        fadeIn.setToValue(1);

        TranslateTransition slideIn = new TranslateTransition(
                Duration.millis(250), notificationBox
        );

        slideIn.setFromY(-10);
        slideIn.setToY(0);

        fadeIn.play();
        slideIn.play();

        notificationTimer = new PauseTransition(
                Duration.seconds(3)
        );

        notificationTimer.setOnFinished(event -> {

            FadeTransition fadeOut = new FadeTransition(
                    Duration.millis(250), notificationBox
            );

            fadeOut.setFromValue(1);
            fadeOut.setToValue(0);

            TranslateTransition slideOut = new TranslateTransition(
                    Duration.millis(250), notificationBox
            );

            slideOut.setFromY(0);
            slideOut.setToY(-10);

            fadeOut.setOnFinished(fadeEvent -> {
                popup.hide();

                if (notificationPopup == popup) {
                    notificationPopup = null;
                }
            });

            fadeOut.play();
            slideOut.play();
        });

        notificationTimer.play();
    }

    // ==========================================
    // ITEM FORM DATA
    // ==========================================

    private static class ItemForm {

        private final String name;
        private final String category;
        private final String description;
        private final String location;
        private final String condition;
        private final int total;
        private final int available;

        private ItemForm(
                String name,
                String category,
                String description,
                String location,
                String condition,
                int total,
                int available) {

            this.name = name;
            this.category = category;
            this.description = description;
            this.location = location;
            this.condition = condition;
            this.total = total;
            this.available = available;
        }
    }

    // ==========================================
    // TABLE ROW DATA
    // ==========================================

    public static class ItemRow {

        private final int itemId;
        private final String itemCode;
        private final String itemName;
        private final String category;
        private final String condition;
        private final int totalQuantity;
        private final int availableQuantity;
        private final String pickupLocation;
        private final String status;

        public ItemRow(
                int itemId,
                String itemCode,
                String itemName,
                String category,
                String condition,
                int totalQuantity,
                int availableQuantity,
                String pickupLocation,
                String status) {

            this.itemId = itemId;
            this.itemCode = itemCode;
            this.itemName = itemName;
            this.category = category;
            this.condition = condition;
            this.totalQuantity = totalQuantity;
            this.availableQuantity = availableQuantity;
            this.pickupLocation = pickupLocation;
            this.status = status;
        }

        public int getItemId() { return itemId; }
        public String getItemCode() { return itemCode; }
        public String getItemName() { return itemName; }
        public String getCategory() { return category; }
        public String getCondition() { return condition; }
        public int getTotalQuantity() { return totalQuantity; }
        public int getAvailableQuantity() { return availableQuantity; }
        public String getPickupLocation() { return pickupLocation; }
        public String getStatus() { return status; }
    }
}
