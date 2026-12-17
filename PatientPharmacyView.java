package com.pharmaguide360.gui.views;

import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.gui.components.AppIcons;
import com.pharmaguide360.gui.components.HealthcareCards;
import com.pharmaguide360.gui.components.ImageAssetManager;
import com.pharmaguide360.gui.components.NotificationBar;
import com.pharmaguide360.gui.components.UiComponents;
import com.pharmaguide360.gui.components.UiComponents.BadgeTone;
import com.pharmaguide360.gui.controllers.PatientPharmacyController;
import com.pharmaguide360.gui.controllers.PatientPharmacyController.CartLine;
import com.pharmaguide360.gui.controllers.PatientPharmacyController.DemoCardScenario;
import com.pharmaguide360.gui.controllers.PatientPharmacyController.PaymentMethodOption;
import com.pharmaguide360.gui.theme.ThemePalette;
import com.pharmaguide360.gui.theme.UiStyles;
import com.pharmaguide360.medicines.Medicine;
import com.pharmaguide360.payment.PaymentResult;
import com.pharmaguide360.pharmacy.InventoryItem;
import com.pharmaguide360.pharmacy.Order;
import com.pharmaguide360.pharmacy.Pharmacy;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Pure JavaFX Patient Pharmacy Browser, Shopping Cart, Order History, and Safe Payment Simulation screen.
 */
public class PatientPharmacyView extends VBox {
    private final AppContext context;
    private final PatientPharmacyController controller;
    private final MainShellView shell;

    private final VBox bannerContainer = new VBox();
    private final VBox pharmacyCard = new VBox(UiStyles.SPACE_SM);
    private final Label pharmaciesTitle = new Label();
    private final TextField pharmacySearchField = new TextField();
    private final Button searchPharmBtn = new Button();
    private final Button showAllPharmBtn = new Button();
    private final FlowPane pharmacyCardsPane = new FlowPane(UiStyles.SPACE_MD, UiStyles.SPACE_MD);
    private final TableView<Pharmacy> pharmaciesTable = new TableView<>();

    private final Label inventoryTitle = new Label();
    private final TextField inventorySearchField = new TextField();
    private final Button searchInvBtn = new Button();
    private final Button showAllInvBtn = new Button();
    private final TableView<InventoryItem> inventoryTable = new TableView<>();
    private final Label medicineDetailsLabel = new Label();
    private final Label qtyLabel = new Label();
    private final TextField qtyField = new TextField("1");
    private final Button addToCartBtn = new Button();

    private final VBox cartCard = new VBox(UiStyles.SPACE_SM);
    private final Label cartTitle = new Label();
    private final TableView<CartLine> cartTable = new TableView<>();
    private final Label cartTotalLabel = new Label();
    private final TextField editCartQtyField = new TextField("1");
    private final Button updateCartQtyBtn = new Button();
    private final Button removeCartBtn = new Button();
    private final Button clearCartBtn = new Button();
    private final Button placeOrderBtn = new Button();
    private final Button placeConfirmOrderBtn = new Button();

    private final VBox ordersCard = new VBox(UiStyles.SPACE_SM);
    private final Label ordersTitle = new Label();
    private final Button refreshOrdersBtn = new Button();
    private final TableView<Order> ordersTable = new TableView<>();
    private final ListView<String> orderItemsList = new ListView<>();
    private final Button confirmOrderBtn = new Button();
    private final Button cancelOrderBtn = new Button();

    private final Label paymentTitle = new Label();
    private final Label paymentNoticeLabel = new Label();
    private final Label methodLabel = new Label();
    private final ComboBox<PaymentMethodOption> methodBox = new ComboBox<>();
    private final Label cashLabel = new Label();
    private final TextField cashField = new TextField();
    private final Label payerLabel = new Label();
    private final TextField payerField = new TextField();
    private final Label scenarioLabel = new Label();
    private final ComboBox<DemoCardScenario> scenarioBox = new ComboBox<>();
    private final Button payOrderBtn = new Button();

    private final Map<Integer, String> medicineNames = new HashMap<>();
    private final Map<Integer, String> pharmacyNames = new HashMap<>();

    public PatientPharmacyView(AppContext context, PatientPharmacyController controller, MainShellView shell) {
        this.context = context;
        this.controller = controller;
        this.shell = shell;
        setSpacing(UiStyles.SPACE_MD);

        buildPharmacyAndInventoryCard();
        buildCartCard();
        buildOrdersAndPaymentCard();

        getChildren().addAll(bannerContainer, pharmacyCard, cartCard, ordersCard);
        refreshAll();
    }

    private void buildPharmacyAndInventoryCard() {
        searchPharmBtn.setOnAction(e -> loadPharmacies(pharmacySearchField.getText()));
        pharmacySearchField.setOnAction(e -> loadPharmacies(pharmacySearchField.getText()));
        showAllPharmBtn.setOnAction(e -> {
            pharmacySearchField.clear();
            loadPharmacies("");
        });
        HBox.setHgrow(pharmacySearchField, Priority.ALWAYS);
        HBox pharmSearchRow = new HBox(UiStyles.SPACE_SM, pharmacySearchField, searchPharmBtn, showAllPharmBtn);
        pharmSearchRow.setAlignment(Pos.CENTER_LEFT);

        pharmaciesTable.getSelectionModel().selectedItemProperty().addListener((obs, o, selected) ->
                loadInventory(selected, inventorySearchField.getText()));

        searchInvBtn.setOnAction(e -> loadInventory(
                pharmaciesTable.getSelectionModel().getSelectedItem(), inventorySearchField.getText()));
        inventorySearchField.setOnAction(e -> loadInventory(
                pharmaciesTable.getSelectionModel().getSelectedItem(), inventorySearchField.getText()));
        showAllInvBtn.setOnAction(e -> {
            inventorySearchField.clear();
            loadInventory(pharmaciesTable.getSelectionModel().getSelectedItem(), "");
        });
        HBox.setHgrow(inventorySearchField, Priority.ALWAYS);
        HBox invSearchRow = new HBox(UiStyles.SPACE_SM, inventorySearchField, searchInvBtn, showAllInvBtn);
        invSearchRow.setAlignment(Pos.CENTER_LEFT);

        inventoryTable.getSelectionModel().selectedItemProperty().addListener((obs, o, item) ->
                showSelectedMedicineDetails(item));
        medicineDetailsLabel.setWrapText(true);

        qtyField.setPrefWidth(80);
        addToCartBtn.setOnAction(e -> handleAddToCart());
        HBox addRow = new HBox(UiStyles.SPACE_SM, qtyLabel, qtyField, addToCartBtn);
        addRow.setAlignment(Pos.CENTER_LEFT);

        pharmacyCard.getChildren().addAll(
                pharmaciesTitle, pharmSearchRow, pharmacyCardsPane, pharmaciesTable,
                inventoryTitle, invSearchRow, inventoryTable,
                medicineDetailsLabel, addRow
        );
    }

    private void buildCartCard() {
        editCartQtyField.setPrefWidth(80);
        updateCartQtyBtn.setOnAction(e -> handleUpdateCartQty());
        removeCartBtn.setOnAction(e -> handleRemoveCartItem());
        clearCartBtn.setOnAction(e -> {
            controller.clearCart();
            refreshCart();
        });
        placeOrderBtn.setOnAction(e -> handlePlaceOrder(false));
        placeConfirmOrderBtn.setOnAction(e -> handlePlaceOrder(true));

        FlowPane actions = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_SM,
                editCartQtyField, updateCartQtyBtn, removeCartBtn, clearCartBtn,
                placeOrderBtn, placeConfirmOrderBtn);
        actions.setAlignment(Pos.CENTER_LEFT);

        cartCard.getChildren().addAll(cartTitle, cartTable, cartTotalLabel, actions);
    }

    private void buildOrdersAndPaymentCard() {
        refreshOrdersBtn.setOnAction(e -> refreshOrders());
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(UiStyles.SPACE_SM, ordersTitle, spacer, refreshOrdersBtn);
        header.setAlignment(Pos.CENTER_LEFT);

        ordersTable.getSelectionModel().selectedItemProperty().addListener((obs, o, order) -> showOrderLines(order));
        confirmOrderBtn.setOnAction(e -> handleConfirmSelectedOrder());
        cancelOrderBtn.setOnAction(e -> handleCancelSelectedOrder());

        HBox orderButtons = new HBox(UiStyles.SPACE_SM, confirmOrderBtn, cancelOrderBtn);
        orderButtons.setAlignment(Pos.CENTER_LEFT);

        paymentNoticeLabel.setWrapText(true);
        methodBox.getItems().setAll(PaymentMethodOption.values());
        methodBox.setValue(PaymentMethodOption.CASH);
        methodBox.setMinWidth(180);
        methodBox.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(PaymentMethodOption item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : context.tr("pharm.method." + item.name()));
            }
        });
        methodBox.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(PaymentMethodOption item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : context.tr("pharm.method." + item.name()));
            }
        });
        methodBox.valueProperty().addListener((obs, o, n) -> updatePaymentMethodVisibility());

        scenarioBox.getItems().setAll(DemoCardScenario.values());
        scenarioBox.setValue(DemoCardScenario.APPROVED);
        scenarioBox.setMinWidth(240);
        scenarioBox.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(DemoCardScenario item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : context.tr("pharm.scenario." + item.name()));
            }
        });
        scenarioBox.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(DemoCardScenario item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : context.tr("pharm.scenario." + item.name()));
            }
        });

        cashField.setPrefWidth(120);
        payerField.setPrefWidth(180);
        payOrderBtn.setOnAction(e -> handlePaySelectedOrder());

        FlowPane paymentRow = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_SM,
                methodLabel, methodBox,
                cashLabel, cashField,
                payerLabel, payerField,
                scenarioLabel, scenarioBox,
                payOrderBtn);
        paymentRow.setAlignment(Pos.CENTER_LEFT);

        ordersCard.getChildren().addAll(
                header, ordersTable, orderItemsList, orderButtons,
                paymentTitle, paymentNoticeLabel, paymentRow
        );
        updatePaymentMethodVisibility();
    }

    public final void refreshAll() {
        medicineNames.clear();
        medicineNames.putAll(controller.getMedicineNamesById());
        loadPharmacies(pharmacySearchField.getText());
        refreshCart();
        refreshOrders();
        applyThemeAndText();
    }

    private void loadPharmacies(String keyword) {
        List<Pharmacy> list = controller.searchPharmacies(keyword);
        for (Pharmacy ph : list) {
            pharmacyNames.put(ph.getPharmacyId(), ph.getName());
        }
        setupPharmacyColumns();
        pharmaciesTable.setItems(FXCollections.observableArrayList(list));
        if (!list.isEmpty()) {
            pharmaciesTable.getSelectionModel().selectFirst();
        } else {
            loadInventory(null, "");
        }
        UiComponents.configureResponsiveTable(pharmaciesTable, context.getPalette());
    }

    private void loadInventory(Pharmacy pharmacy, String keyword) {
        setupInventoryColumns();
        if (pharmacy == null) {
            inventoryTable.setItems(FXCollections.observableArrayList());
            showSelectedMedicineDetails(null);
        } else {
            List<InventoryItem> items = controller.searchPharmacyInventory(pharmacy.getPharmacyId(), keyword);
            inventoryTable.setItems(FXCollections.observableArrayList(items));
            if (!items.isEmpty()) {
                inventoryTable.getSelectionModel().selectFirst();
            } else {
                showSelectedMedicineDetails(null);
            }
        }
        UiComponents.configureResponsiveTable(inventoryTable, context.getPalette());
    }

    private void showSelectedMedicineDetails(InventoryItem item) {
        if (item == null) {
            medicineDetailsLabel.setText(context.tr("med.selectPrompt"));
            return;
        }
        try {
            Medicine med = controller.getMedicineDetails(item.getMedicineId());
            medicineDetailsLabel.setText("#" + med.getMedicineId() + " " + med.getName()
                    + " | " + context.tr("med.col.ingredients") + ": " + med.getActiveIngredients()
                    + " | " + context.tr("med.dosage") + ": " + med.getDosageInformation()
                    + " | " + context.tr("pharm.col.price") + ": " + item.getPrice()
                    + " | " + context.tr("pharm.col.stock") + ": " + item.getQuantity());
        } catch (RuntimeException ex) {
            medicineDetailsLabel.setText(item.toString());
        }
    }

    private void handleAddToCart() {
        Pharmacy ph = pharmaciesTable.getSelectionModel().getSelectedItem();
        InventoryItem inv = inventoryTable.getSelectionModel().getSelectedItem();
        if (ph == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("pharm.selectPharmacyFirst"));
            return;
        }
        if (inv == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("pharm.selectInventoryFirst"));
            return;
        }
        try {
            controller.addToCart(ph.getPharmacyId(), inv.getMedicineId(), qtyField.getText());
            refreshCart();
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    private void handleUpdateCartQty() {
        CartLine selected = cartTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("pharm.selectCartItemFirst"));
            return;
        }
        try {
            controller.updateCartQuantity(selected.medicineId(), editCartQtyField.getText());
            refreshCart();
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    private void handleRemoveCartItem() {
        CartLine selected = cartTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("pharm.selectCartItemFirst"));
            return;
        }
        controller.removeFromCart(selected.medicineId());
        refreshCart();
    }

    private void handlePlaceOrder(boolean confirmImmediately) {
        try {
            Order order = controller.placeOrderFromCart(confirmImmediately);
            refreshCart();
            refreshOrders();
            shell.showNotification(NotificationBar.Level.SUCCESS,
                    context.tr(confirmImmediately ? "pharm.orderConfirmed" : "pharm.orderCreated")
                            + order.getOrderId());
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    private void handleConfirmSelectedOrder() {
        Order selected = ordersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("pharm.selectOrderFirst"));
            return;
        }
        try {
            Order updated = controller.confirmOrder(selected.getOrderId());
            refreshOrders();
            shell.showNotification(NotificationBar.Level.SUCCESS,
                    context.tr("pharm.orderConfirmed") + updated.getOrderId());
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    private void handleCancelSelectedOrder() {
        Order selected = ordersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("pharm.selectOrderFirst"));
            return;
        }
        try {
            Order updated = controller.cancelOrder(selected.getOrderId());
            refreshOrders();
            shell.showNotification(NotificationBar.Level.SUCCESS,
                    context.tr("pharm.orderCancelled") + updated.getOrderId());
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    private void handlePaySelectedOrder() {
        Order selected = ordersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("pharm.selectOrderFirst"));
            return;
        }
        try {
            PaymentResult result = methodBox.getValue() == PaymentMethodOption.CASH
                    ? controller.payOrderCash(selected.getOrderId(), cashField.getText())
                    : controller.payOrderSimulatedCard(selected.getOrderId(),
                            payerField.getText(), scenarioBox.getValue());
            refreshOrders();
            loadInventory(pharmaciesTable.getSelectionModel().getSelectedItem(), inventorySearchField.getText());
            shell.showNotification(
                    result.isSuccess() ? NotificationBar.Level.SUCCESS : NotificationBar.Level.ERROR,
                    result.toString());
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    private void refreshCart() {
        setupCartColumns();
        List<CartLine> lines = controller.getCartLines();
        cartTable.setItems(FXCollections.observableArrayList(lines));
        cartTotalLabel.setText(context.tr("pharm.cartTotal") + ": " + controller.getCartTotal());
        UiComponents.configureResponsiveTable(cartTable, context.getPalette());
    }

    private void refreshOrders() {
        setupOrdersColumns();
        List<Order> orders = controller.getMyOrders();
        ordersTable.setItems(FXCollections.observableArrayList(orders));
        if (!orders.isEmpty()) {
            ordersTable.getSelectionModel().selectLast();
        } else {
            showOrderLines(null);
        }
        UiComponents.configureResponsiveTable(ordersTable, context.getPalette());
    }

    private void showOrderLines(Order order) {
        if (order == null || order.getOrderItems().isEmpty()) {
            orderItemsList.getItems().clear();
        } else {
            orderItemsList.setItems(FXCollections.observableArrayList(
                    order.getOrderItems().stream()
                            .map(line -> medicineNames.getOrDefault(line.getMedicineId(), "#" + line.getMedicineId())
                                    + " x" + line.getQuantity() + " @ " + line.getUnitPrice()
                                    + " = " + line.calculateSubtotal())
                            .toList()));
        }
        UiComponents.configureResponsiveList(orderItemsList, 1, 4, context.getPalette());
    }

    private void updatePaymentMethodVisibility() {
        boolean isCash = methodBox.getValue() == PaymentMethodOption.CASH;
        cashLabel.setVisible(isCash);
        cashLabel.setManaged(isCash);
        cashField.setVisible(isCash);
        cashField.setManaged(isCash);

        payerLabel.setVisible(!isCash);
        payerLabel.setManaged(!isCash);
        payerField.setVisible(!isCash);
        payerField.setManaged(!isCash);
        scenarioLabel.setVisible(!isCash);
        scenarioLabel.setManaged(!isCash);
        scenarioBox.setVisible(!isCash);
        scenarioBox.setManaged(!isCash);
    }

    @SuppressWarnings("unchecked")
    private void setupPharmacyColumns() {
        TableColumn<Pharmacy, Integer> idCol = new TableColumn<>(context.tr("col.id"));
        idCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getPharmacyId()));
        idCol.setMinWidth(55);
        idCol.setMaxWidth(80);

        TableColumn<Pharmacy, String> nameCol = new TableColumn<>(context.tr("col.name"));
        nameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getName()));

        TableColumn<Pharmacy, String> addrCol = new TableColumn<>(context.tr("pharm.col.address"));
        addrCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getAddress()));

        TableColumn<Pharmacy, String> phoneCol = new TableColumn<>(context.tr("pharm.col.phone"));
        phoneCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPhone()));

        pharmaciesTable.getColumns().setAll(idCol, nameCol, addrCol, phoneCol);
    }

    @SuppressWarnings("unchecked")
    private void setupInventoryColumns() {
        TableColumn<InventoryItem, Integer> idCol = new TableColumn<>(context.tr("col.id"));
        idCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getMedicineId()));
        idCol.setMinWidth(55);
        idCol.setMaxWidth(80);

        TableColumn<InventoryItem, String> medCol = new TableColumn<>(context.tr("col.medicine"));
        medCol.setCellValueFactory(c -> new SimpleStringProperty(
                medicineNames.getOrDefault(c.getValue().getMedicineId(), "#" + c.getValue().getMedicineId())));

        TableColumn<InventoryItem, String> priceCol = new TableColumn<>(context.tr("pharm.col.price"));
        priceCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPrice().toPlainString()));

        TableColumn<InventoryItem, Integer> stockCol = new TableColumn<>(context.tr("pharm.col.stock"));
        stockCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getQuantity()));

        inventoryTable.getColumns().setAll(idCol, medCol, priceCol, stockCol);
    }

    @SuppressWarnings("unchecked")
    private void setupCartColumns() {
        TableColumn<CartLine, Integer> idCol = new TableColumn<>(context.tr("col.id"));
        idCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().medicineId()));
        idCol.setMinWidth(55);
        idCol.setMaxWidth(80);

        TableColumn<CartLine, String> nameCol = new TableColumn<>(context.tr("col.medicine"));
        nameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().medicineName()));

        TableColumn<CartLine, String> priceCol = new TableColumn<>(context.tr("pharm.col.price"));
        priceCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().unitPrice().toPlainString()));

        TableColumn<CartLine, Integer> qtyCol = new TableColumn<>(context.tr("pharm.qtyLabel"));
        qtyCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().quantity()));

        TableColumn<CartLine, String> subCol = new TableColumn<>(context.tr("pharm.col.subtotal"));
        subCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().subtotal().toPlainString()));

        cartTable.getColumns().setAll(idCol, nameCol, priceCol, qtyCol, subCol);
    }

    @SuppressWarnings("unchecked")
    private void setupOrdersColumns() {
        TableColumn<Order, Integer> idCol = new TableColumn<>(context.tr("col.id"));
        idCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getOrderId()));
        idCol.setMinWidth(55);
        idCol.setMaxWidth(80);

        TableColumn<Order, String> dateCol = new TableColumn<>(context.tr("col.date"));
        dateCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getOrderDate().toLocalDate().toString()));

        TableColumn<Order, String> pharmCol = new TableColumn<>(context.tr("col.pharmacy"));
        pharmCol.setCellValueFactory(c -> new SimpleStringProperty(
                pharmacyNames.getOrDefault(c.getValue().getPharmacyId(), "#" + c.getValue().getPharmacyId())));

        TableColumn<Order, String> statusCol = new TableColumn<>(context.tr("col.status"));
        statusCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getStatus().name()));
        statusCol.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setGraphic(null);
                    setText(null);
                } else {
                    setText(null);
                    setGraphic(UiComponents.statusBadge(item, UiComponents.toneForStatus(item), context.getPalette()));
                }
            }
        });

        TableColumn<Order, String> totalCol = new TableColumn<>(context.tr("col.total"));
        totalCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getTotalAmount().toPlainString()));

        TableColumn<Order, String> payCol = new TableColumn<>(context.tr("col.payment"));
        payCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().isPaid() ? c.getValue().getPaymentMethod() + " (" + c.getValue().getPaymentReference() + ")" : "-"));

        ordersTable.getColumns().setAll(idCol, dateCol, pharmCol, statusCol, totalCol, payCol);
    }

    public void applyThemeAndText() {
        ThemePalette palette = context.getPalette();
        bannerContainer.getChildren().setAll(HealthcareCards.sectionBanner(
                context.tr("nav.pharmacy"),
                context.tr("pharm.paymentNotice"),
                AppIcons.IconType.PHARMACY,
                ImageAssetManager.ILL_PHARMACY_DELIVERY,
                context.tr("hero.patient.badge"),
                BadgeTone.TEAL,
                palette
        ));

        UiComponents.styleCard(pharmacyCard, palette);
        pharmacyCardsPane.getChildren().clear();
        List<Pharmacy> visiblePharms = pharmaciesTable.getItems();
        if (visiblePharms != null && !visiblePharms.isEmpty()) {
            for (Pharmacy p : visiblePharms) {
                pharmacyCardsPane.getChildren().add(HealthcareCards.pharmacyCard(
                        p, context.getLanguage(), palette, () -> {
                            pharmaciesTable.getSelectionModel().select(p);
                            pharmaciesTable.scrollTo(p);
                        }));
            }
        }
        pharmaciesTitle.setText(context.tr("pharm.pharmaciesTitle"));
        pharmaciesTitle.setGraphic(AppIcons.icon(AppIcons.IconType.PHARMACY, 16, palette.getPrimary()));
        pharmaciesTitle.setGraphicTextGap(8);
        pharmaciesTitle.setFont(UiStyles.FONT_SUBTITLE);
        pharmaciesTitle.setTextFill(palette.getTextPrimary());
        pharmacySearchField.setPromptText(context.tr("pharm.searchPharmacyPlaceholder"));
        UiComponents.styleTextInput(pharmacySearchField, palette);
        searchPharmBtn.setText(context.tr("common.search"));
        showAllPharmBtn.setText(context.tr("common.showAll"));
        UiComponents.stylePrimaryButton(searchPharmBtn, palette);
        UiComponents.styleSecondaryButton(showAllPharmBtn, palette);
        pharmaciesTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.PHARM_SHIFA, context.tr("pharm.pharmaciesTitle"),
                context.tr("common.noData"), palette));
        UiComponents.configureResponsiveTable(pharmaciesTable, palette);

        inventoryTitle.setText(context.tr("pharm.inventoryTitle"));
        inventoryTitle.setGraphic(AppIcons.icon(AppIcons.IconType.MEDICINE, 16, palette.getTeal()));
        inventoryTitle.setGraphicTextGap(8);
        inventoryTitle.setFont(UiStyles.FONT_BODY_BOLD);
        inventoryTitle.setTextFill(palette.getTextPrimary());
        inventorySearchField.setPromptText(context.tr("pharm.searchInventoryPlaceholder"));
        UiComponents.styleTextInput(inventorySearchField, palette);
        searchInvBtn.setText(context.tr("common.search"));
        showAllInvBtn.setText(context.tr("common.showAll"));
        UiComponents.stylePrimaryButton(searchInvBtn, palette);
        UiComponents.styleSecondaryButton(showAllInvBtn, palette);
        inventoryTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.MED_NSAID, context.tr("pharm.inventoryTitle"),
                context.tr("common.noData"), palette));
        UiComponents.configureResponsiveTable(inventoryTable, palette);

        medicineDetailsLabel.setFont(UiStyles.FONT_SMALL);
        medicineDetailsLabel.setTextFill(palette.getTextSecondary());
        qtyLabel.setText(context.tr("pharm.qtyLabel"));
        qtyLabel.setFont(UiStyles.FONT_BODY_BOLD);
        qtyLabel.setTextFill(palette.getTextPrimary());
        UiComponents.styleTextInput(qtyField, palette);
        addToCartBtn.setText(context.tr("pharm.addToCartBtn"));
        UiComponents.styleTealButton(addToCartBtn, palette);

        UiComponents.styleCard(cartCard, palette);
        cartCard.setBorder(UiStyles.accentTopBorder(palette.getTeal(), palette.getBorder(), UiStyles.RADIUS_MD));
        cartTitle.setText(context.tr("pharm.cartTitle"));
        cartTitle.setGraphic(AppIcons.icon(AppIcons.IconType.CART, 16, palette.getTeal()));
        cartTitle.setGraphicTextGap(8);
        cartTitle.setFont(UiStyles.FONT_SUBTITLE);
        cartTitle.setTextFill(palette.getTextPrimary());
        cartTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.ILL_PHARMACY_DELIVERY, context.tr("pharm.cartTitle"),
                context.tr("pharm.cartEmpty"), palette));
        UiComponents.configureResponsiveTable(cartTable, palette);
        cartTotalLabel.setFont(UiStyles.FONT_BODY_BOLD);
        cartTotalLabel.setTextFill(palette.getTeal());
        cartTotalLabel.setText(context.tr("pharm.cartTotal") + ": " + controller.getCartTotal());
        UiComponents.styleTextInput(editCartQtyField, palette);
        updateCartQtyBtn.setText(context.tr("pharm.updateQtyBtn"));
        removeCartBtn.setText(context.tr("pharm.removeCartBtn"));
        clearCartBtn.setText(context.tr("pharm.clearCartBtn"));
        placeOrderBtn.setText(context.tr("pharm.placeOrderBtn"));
        placeConfirmOrderBtn.setText(context.tr("pharm.placeAndConfirmBtn"));
        UiComponents.styleSecondaryButton(updateCartQtyBtn, palette);
        UiComponents.styleSecondaryButton(removeCartBtn, palette);
        UiComponents.styleSecondaryButton(clearCartBtn, palette);
        UiComponents.styleSecondaryButton(placeOrderBtn, palette);
        UiComponents.styleTealButton(placeConfirmOrderBtn, palette);

        UiComponents.styleCard(ordersCard, palette);
        ordersTitle.setText(context.tr("pharm.ordersTitle"));
        ordersTitle.setGraphic(AppIcons.icon(AppIcons.IconType.ORDERS, 16, palette.getPrimary()));
        ordersTitle.setGraphicTextGap(8);
        ordersTitle.setFont(UiStyles.FONT_SUBTITLE);
        ordersTitle.setTextFill(palette.getTextPrimary());
        refreshOrdersBtn.setText(context.tr("common.refresh"));
        UiComponents.styleSecondaryButton(refreshOrdersBtn, palette);
        ordersTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.ILL_PHARMACY_DELIVERY, context.tr("pharm.ordersTitle"),
                context.tr("patient.dash.emptyOrders"), palette));
        UiComponents.configureResponsiveTable(ordersTable, palette);
        orderItemsList.setPlaceholder(UiComponents.emptyStatePane(
                AppIcons.IconType.EMPTY, context.tr("col.items"),
                context.tr("common.noData"), palette));
        UiComponents.configureResponsiveList(orderItemsList, 1, 4, palette);
        confirmOrderBtn.setText(context.tr("pharm.confirmOrderBtn"));
        cancelOrderBtn.setText(context.tr("pharm.cancelOrderBtn"));
        UiComponents.stylePrimaryButton(confirmOrderBtn, palette);
        UiComponents.styleDangerButton(cancelOrderBtn, palette);

        paymentTitle.setText(context.tr("pharm.paymentTitle"));
        paymentTitle.setFont(UiStyles.FONT_BODY_BOLD);
        paymentTitle.setTextFill(palette.getTextPrimary());
        paymentNoticeLabel.setText(context.tr("pharm.paymentNotice"));
        paymentNoticeLabel.setFont(UiStyles.FONT_SMALL);
        paymentNoticeLabel.setTextFill(palette.getWarning());

        methodLabel.setText(context.tr("pharm.paymentMethod"));
        methodLabel.setFont(UiStyles.FONT_BODY_BOLD);
        methodLabel.setTextFill(palette.getTextPrimary());
        UiComponents.styleComboBox(methodBox, palette);
        PaymentMethodOption selMethod = methodBox.getValue();
        methodBox.setValue(null);
        methodBox.setValue(selMethod == null ? PaymentMethodOption.CASH : selMethod);

        cashLabel.setText(context.tr("pharm.cashTendered"));
        cashLabel.setFont(UiStyles.FONT_BODY_BOLD);
        cashLabel.setTextFill(palette.getTextPrimary());
        UiComponents.styleTextInput(cashField, palette);

        payerLabel.setText(context.tr("pharm.payerName"));
        payerLabel.setFont(UiStyles.FONT_BODY_BOLD);
        payerLabel.setTextFill(palette.getTextPrimary());
        UiComponents.styleTextInput(payerField, palette);

        scenarioLabel.setText(context.tr("pharm.demoScenario"));
        scenarioLabel.setFont(UiStyles.FONT_BODY_BOLD);
        scenarioLabel.setTextFill(palette.getTextPrimary());
        UiComponents.styleComboBox(scenarioBox, palette);
        DemoCardScenario selScenario = scenarioBox.getValue();
        scenarioBox.setValue(null);
        scenarioBox.setValue(selScenario == null ? DemoCardScenario.APPROVED : selScenario);

        payOrderBtn.setText(context.tr("pharm.payOrderBtn"));
        UiComponents.styleTealButton(payOrderBtn, palette);
    }

    public TableView<Pharmacy> getPharmaciesTable() {
        return pharmaciesTable;
    }

    public TableView<InventoryItem> getInventoryTable() {
        return inventoryTable;
    }

    public TextField getQtyField() {
        return qtyField;
    }

    public Button getAddToCartButton() {
        return addToCartBtn;
    }

    public TableView<CartLine> getCartTable() {
        return cartTable;
    }

    public Button getPlaceConfirmOrderButton() {
        return placeConfirmOrderBtn;
    }

    public TableView<Order> getOrdersTable() {
        return ordersTable;
    }

    public ComboBox<PaymentMethodOption> getMethodBox() {
        return methodBox;
    }

    public TextField getCashField() {
        return cashField;
    }

    public TextField getPayerField() {
        return payerField;
    }

    public ComboBox<DemoCardScenario> getScenarioBox() {
        return scenarioBox;
    }

    public Button getPayOrderButton() {
        return payOrderBtn;
    }
}
