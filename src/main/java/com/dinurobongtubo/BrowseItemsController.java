package com.dinurobongtubo;

import java.io.IOException;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;

import javafx.animation.FadeTransition;
import javafx.animation.TranslateTransition;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

public class BrowseItemsController {

    @FXML private Label profileInitials;
    @FXML private Label profileName;
    @FXML private Label profileDetails;

    @FXML private TextField searchField;
    @FXML private FlowPane catalogGrid;

    @FXML private VBox mainContent;
    @FXML private ScrollPane mainScroll;
    @FXML private VBox borrowFormPanel;

    @FXML private Label itemNameLabel;
    @FXML private Label availableStockLabel;
    @FXML private Label formMessage;
    @FXML private Label pageFeedback;

    @FXML private Spinner<Integer> quantitySpinner;
    @FXML private TextArea purposeField;
    @FXML private DatePicker pickupDatePicker;
    @FXML private DatePicker dueDatePicker;

    private final ObservableList<Item> allItems =
            FXCollections.observableArrayList();

    private String selectedCategory = "All";

    private Item selectedItem;

    @FXML
    public void initialize() {

        // DISPLAY LOGGED-IN STUDENT
        if (StudentSession.fullName != null) {

            String fullName = StudentSession.fullName;

            profileName.setText(fullName);

            String[] nameParts = fullName.trim().split("\\s+");
            String initials = "";

            for (String part : nameParts) {
                if (!part.isEmpty()) {
                    initials += part.charAt(0);
                }
            }

            profileInitials.setText(
                initials.length() > 2
                    ? initials.substring(0, 2).toUpperCase()
                    : initials.toUpperCase()
            );
        }

        if (StudentSession.studentId != null) {
            profileDetails.setText(StudentSession.studentId);
        }

        // SEARCH LISTENER
        searchField.textProperty().addListener(
            (observable, oldValue, newValue) -> displayItems()
        );

        // LOAD ITEMS
        loadItems();
    }

    // LOAD ITEMS FROM DATABASE
    private void loadItems() {

        allItems.clear();

        String sql =
            "SELECT item_id, item_code, item_name, category, " +
            "description, pickup_location, " +
            "total_quantity, available_quantity " +
            "FROM items ORDER BY item_name";

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {

            while (result.next()) {

                Item item = new Item(
                    result.getInt("item_id"),
                    result.getString("item_code"),
                    result.getString("item_name"),
                    result.getString("category"),
                    result.getString("description"),
                    result.getString("pickup_location"),
                    result.getInt("total_quantity"),
                    result.getInt("available_quantity")
                );

                allItems.add(item);
            }

            displayItems();

        } catch (SQLException e) {

            e.printStackTrace();

            showAlert(
                Alert.AlertType.ERROR,
                "Database Error",
                "Unable to load items from the database.\n\n"
                    + e.getMessage()
            );
        }
    }

    // DISPLAY AND FILTER ITEMS
    private void displayItems() {

        catalogGrid.getChildren().clear();

        String searchText = searchField.getText();

        if (searchText == null) {
            searchText = "";
        }

        searchText = searchText.toLowerCase().trim();

        for (Item item : allItems) {

            // CATEGORY FILTER
            if (!selectedCategory.equals("All")
                    && !safeText(item.getCategory())
                    .equalsIgnoreCase(selectedCategory)) {
                continue;
            }

            // SEARCH FILTER
            String itemName =
                safeText(item.getItemName()).toLowerCase();

            String itemCode =
                safeText(item.getItemCode()).toLowerCase();

            String description =
                safeText(item.getDescription()).toLowerCase();

            if (!itemName.contains(searchText)
                    && !itemCode.contains(searchText)
                    && !description.contains(searchText)) {
                continue;
            }

            catalogGrid.getChildren().add(createItemCard(item));
        }

        // EMPTY MESSAGE
        if (catalogGrid.getChildren().isEmpty()) {

            Label emptyLabel = new Label("No items found.");

            emptyLabel.setStyle(
                "-fx-font-size: 15px; -fx-text-fill: #777777;"
            );

            catalogGrid.getChildren().add(emptyLabel);
        }
    }

    // CREATE ITEM CARD
    private VBox createItemCard(Item item) {

        VBox card = new VBox(10);

        card.getStyleClass().add("item-card");
        card.setPadding(new Insets(18));
        card.setPrefWidth(250);
        card.setMinWidth(230);

        Label category = new Label(
            safeText(item.getCategory())
        );
        category.getStyleClass().add("item-category");

        Label availability = new Label(
            item.getAvailableQuantity() > 0
                ? "Available"
                : "Unavailable"
        );

        availability.getStyleClass().add("available-badge");

        if (item.getAvailableQuantity() <= 0) {

            availability.setStyle(
                "-fx-background-color: #FCE8E8;" +
                "-fx-text-fill: #B42318;"
            );
        }

        HBox topRow = new HBox(8, category, availability);
        topRow.setAlignment(Pos.CENTER_LEFT);

        Label name = new Label(item.getItemName());
        name.getStyleClass().add("item-name");
        name.setWrapText(true);

        Label description = new Label(
            safeText(item.getDescription())
        );

        description.getStyleClass().add("item-description");
        description.setWrapText(true);

        Label code = new Label(
            "Item Code: " + safeText(item.getItemCode())
        );

        Label pickup = new Label(
            "Pickup: " + safeText(item.getPickupLocation())
        );

        Label stock = new Label(
            "Available Stock: " + item.getAvailableQuantity()
            + " / " + item.getTotalQuantity()
        );

        stock.getStyleClass().add("item-stock");

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        Button requestButton = new Button("Request to Borrow");

        requestButton.getStyleClass().add("item-button");
        requestButton.setMaxWidth(Double.MAX_VALUE);

        requestButton.setDisable(item.getAvailableQuantity() <= 0);

        requestButton.setOnAction(
            event -> openBorrowRequestForm(item)
        );

        card.getChildren().addAll(
            topRow,
            name,
            description,
            code,
            pickup,
            stock,
            spacer,
            requestButton
        );

        return card;
    }

    // OPEN SLIDE-DOWN BORROWING FORM
    private void openBorrowRequestForm(Item item) {

        selectedItem = item;

        itemNameLabel.setText(item.getItemName());

        availableStockLabel.setText(
            item.getAvailableQuantity() + " unit(s)"
        );

        quantitySpinner.setValueFactory(
            new SpinnerValueFactory.IntegerSpinnerValueFactory(
                1,
                item.getAvailableQuantity(),
                1
            )
        );

        purposeField.clear();

        pickupDatePicker.setValue(LocalDate.now());

        dueDatePicker.setValue(LocalDate.now().plusDays(7));

        formMessage.setText("");
        formMessage.setVisible(false);
        formMessage.setManaged(false);

        pageFeedback.setVisible(false);
        pageFeedback.setManaged(false);

        // SHOW FORM
        if (!borrowFormPanel.isVisible()) {

            borrowFormPanel.setManaged(true);
            borrowFormPanel.setVisible(true);

            borrowFormPanel.setOpacity(0);
            borrowFormPanel.setTranslateY(-20);

            FadeTransition fade = new FadeTransition(
                Duration.millis(250),
                borrowFormPanel
            );

            fade.setFromValue(0);
            fade.setToValue(1);

            TranslateTransition slide = new TranslateTransition(
                Duration.millis(250),
                borrowFormPanel
            );

            slide.setFromY(-20);
            slide.setToY(0);

            fade.play();
            slide.play();
        }

        // SCROLL TO THE FORM
        Platform.runLater(() -> {
            if (mainScroll != null) {
                mainScroll.setVvalue(1.0);
            }

            borrowFormPanel.requestFocus();
        });
    }

    // CLOSE SLIDE-DOWN FORM
    @FXML
    private void closeBorrowRequestForm() {

        if (!borrowFormPanel.isVisible()) {
            return;
        }

        FadeTransition fade = new FadeTransition(
            Duration.millis(200),
            borrowFormPanel
        );

        fade.setFromValue(borrowFormPanel.getOpacity());
        fade.setToValue(0);

        TranslateTransition slide = new TranslateTransition(
            Duration.millis(200),
            borrowFormPanel
        );

        slide.setFromY(0);
        slide.setToY(-15);

        fade.setOnFinished(event -> {

            borrowFormPanel.setVisible(false);
            borrowFormPanel.setManaged(false);

            borrowFormPanel.setOpacity(1);
            borrowFormPanel.setTranslateY(0);

            selectedItem = null;
        });

        fade.play();
        slide.play();
    }

    // SHOW FORM VALIDATION MESSAGE
    private void showFormMessage(String message) {

        formMessage.setText(message);
        formMessage.setManaged(true);
        formMessage.setVisible(true);
    }

    // SUBMIT BORROWING REQUEST
    @FXML
    private void submitBorrowRequest() {

        if (selectedItem == null) {
            return;
        }

        String purpose = purposeField.getText().trim();

        LocalDate pickupDate = pickupDatePicker.getValue();
        LocalDate dueDate = dueDatePicker.getValue();

        // PURPOSE VALIDATION
        if (purpose.isEmpty()) {
            showFormMessage(
                "Please enter your reason for borrowing."
            );
            return;
        }

        // DATE VALIDATION
        if (pickupDate == null || dueDate == null) {
            showFormMessage(
                "Please select both the borrowing date and expected return date."
            );
            return;
        }

        if (pickupDate.isBefore(LocalDate.now())) {
            showFormMessage(
                "The borrowing date cannot be in the past."
            );
            return;
        }

        if (!dueDate.isAfter(pickupDate)) {
            showFormMessage(
                "The expected return date must be after the borrowing date."
            );
            return;
        }

        int quantity = quantitySpinner.getValue();

        boolean saved = saveBorrowRequest(
            selectedItem,
            quantity,
            purpose,
            pickupDate,
            dueDate
        );

        if (saved) {

            pageFeedback.setText(
                "Your borrowing request for "
                + selectedItem.getItemName()
                + " has been submitted successfully! Status: Pending."
            );

            pageFeedback.setManaged(true);
            pageFeedback.setVisible(true);

            closeBorrowRequestForm();
        }
    }

    // SAVE REQUEST TO MYSQL
    private boolean saveBorrowRequest(
            Item item,
            int quantity,
            String purpose,
            LocalDate pickupDate,
            LocalDate dueDate) {

        if (StudentSession.studentId == null) {

            showFormMessage(
                "Student information is missing. Please log in again."
            );

            return false;
        }

        String userSql =
            "SELECT user_id FROM users WHERE student_id = ?";

        String stockSql =
            "SELECT available_quantity FROM items WHERE item_id = ?";

        String insertSql =
            "INSERT INTO borrow_requests " +
            "(user_id, item_id, quantity, purpose, " +
            "pickup_date, due_date, status) " +
            "VALUES (?, ?, ?, ?, ?, ?, 'Pending')";

        try (Connection connection = DatabaseConnection.getConnection()) {

            int userId;

            // FIND LOGGED-IN USER
            try (PreparedStatement userStatement =
                    connection.prepareStatement(userSql)) {

                userStatement.setString(
                    1,
                    StudentSession.studentId
                );

                try (ResultSet userResult =
                        userStatement.executeQuery()) {

                    if (!userResult.next()) {

                        showFormMessage(
                            "Your account could not be found."
                        );

                        return false;
                    }

                    userId = userResult.getInt("user_id");
                }
            }

            // CHECK LATEST AVAILABLE STOCK
            try (PreparedStatement stockStatement =
                    connection.prepareStatement(stockSql)) {

                stockStatement.setInt(1, item.getItemId());

                try (ResultSet stockResult =
                        stockStatement.executeQuery()) {

                    if (!stockResult.next()) {

                        showFormMessage(
                            "This item no longer exists."
                        );

                        return false;
                    }

                    int currentStock =
                        stockResult.getInt("available_quantity");

                    if (currentStock <= 0 || quantity > currentStock) {

                        showFormMessage(
                            "The available quantity has changed. Please refresh the Browse Items page."
                        );

                        loadItems();

                        return false;
                    }
                }
            }

            // INSERT BORROWING REQUEST
            try (PreparedStatement insertStatement =
                    connection.prepareStatement(insertSql)) {

                insertStatement.setInt(1, userId);
                insertStatement.setInt(2, item.getItemId());
                insertStatement.setInt(3, quantity);
                insertStatement.setString(4, purpose);

                insertStatement.setDate(
                    5,
                    Date.valueOf(pickupDate)
                );

                insertStatement.setDate(
                    6,
                    Date.valueOf(dueDate)
                );

                int rowsInserted =
                    insertStatement.executeUpdate();

                if (rowsInserted > 0) {

                    loadItems();

                    return true;
                }
            }

        } catch (SQLException e) {

            e.printStackTrace();

            showFormMessage(
                "Unable to submit your request: " + e.getMessage()
            );
        }

        return false;
    }

    // CATEGORY FILTERS
    @FXML
    private void showAllItems() {
        selectedCategory = "All";
        displayItems();
    }

    @FXML
    private void showElectronics() {
        selectedCategory = "Electronics";
        displayItems();
    }

    @FXML
    private void showLaboratory() {
        selectedCategory = "Laboratory";
        displayItems();
    }

    @FXML
    private void showEngineering() {
        selectedCategory = "Engineering";
        displayItems();
    }

    @FXML
    private void showSports() {
        selectedCategory = "Sports";
        displayItems();
    }

    // SIDEBAR NAVIGATION
    @FXML
    private void showDashboard() throws IOException {
        App.setRoot("student-dashboard");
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

    // HELPER METHODS
    private String safeText(String value) {
        return value == null ? "" : value;
    }

    private void showAlert(
            Alert.AlertType type,
            String title,
            String message) {

        Alert alert = new Alert(type);

        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);

        alert.showAndWait();
    }

    // ITEM MODEL
    private static class Item {

        private final int itemId;
        private final String itemCode;
        private final String itemName;
        private final String category;
        private final String description;
        private final String pickupLocation;
        private final int totalQuantity;
        private final int availableQuantity;

        public Item(
                int itemId,
                String itemCode,
                String itemName,
                String category,
                String description,
                String pickupLocation,
                int totalQuantity,
                int availableQuantity) {

            this.itemId = itemId;
            this.itemCode = itemCode;
            this.itemName = itemName;
            this.category = category;
            this.description = description;
            this.pickupLocation = pickupLocation;
            this.totalQuantity = totalQuantity;
            this.availableQuantity = availableQuantity;
        }

        public int getItemId() {
            return itemId;
        }

        public String getItemCode() {
            return itemCode;
        }

        public String getItemName() {
            return itemName;
        }

        public String getCategory() {
            return category;
        }

        public String getDescription() {
            return description;
        }

        public String getPickupLocation() {
            return pickupLocation;
        }

        public int getTotalQuantity() {
            return totalQuantity;
        }

        public int getAvailableQuantity() {
            return availableQuantity;
        }
    }
}
