package com.pharmaguide360.gui.views;

import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.gui.components.AppIcons;
import com.pharmaguide360.gui.components.HealthcareCards;
import com.pharmaguide360.gui.components.ImageAssetManager;
import com.pharmaguide360.gui.components.NotificationBar;
import com.pharmaguide360.gui.components.UiComponents;
import com.pharmaguide360.gui.components.UiComponents.BadgeTone;
import com.pharmaguide360.gui.controllers.AdminPharmacyOperationsController;
import com.pharmaguide360.gui.theme.ThemePalette;
import com.pharmaguide360.gui.theme.UiStyles;
import com.pharmaguide360.pharmacy.Order;
import com.pharmaguide360.pharmacy.OrderItem;
import com.pharmaguide360.pharmacy.OrderStatus;
import java.util.List;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Administrator Pharmacy Order Management screen: filter all orders, inspect line items and
 * payment references, and execute valid status transitions through {@link com.pharmaguide360.services.PharmacyService}.
 */
public class AdminOrdersView extends VBox {
    private static final String ALL_TOKEN = "ALL";

    private final AppContext context;
    private final AdminPharmacyOperationsController controller;
    private final MainShellView shell;

    private final VBox bannerContainer = new VBox();
    private final VBox listCard = new VBox(UiStyles.SPACE_SM);
    private final Label listTitle = new Label();
    private final TextField searchField = new TextField();
    private final ComboBox<String> statusCombo = new ComboBox<>();
    private final DatePicker datePicker = new DatePicker();
    private final Button searchBtn = new Button();
    private final Button clearBtn = new Button();
    private final Button refreshBtn = new Button();
    private final TableView<Order> ordersTable = new TableView<>();

    private final VBox detailsCard = new VBox(UiStyles.SPACE_SM);
    private final Label detailsTitle = new Label();
    private final Label detailsLabel = new Label();
    private final TableView<OrderItem> itemsTable = new TableView<>();
    private final Button confirmBtn = new Button();
    private final Button completeBtn = new Button();
    private final Button cancelBtn = new Button();

    public AdminOrdersView(AppContext context, AdminPharmacyOperationsController controller,
                           MainShellView shell) {
        this.context = context;
        this.controller = controller;
        this.shell = shell;
        setSpacing(UiStyles.SPACE_MD);

        buildListCard();
        buildDetailsCard();

        getChildren().addAll(bannerContainer, listCard, detailsCard);
        refreshTable();
    }

    private void buildListCard() {
        statusCombo.getItems().setAll(
                ALL_TOKEN,
                OrderStatus.PENDING.name(),
                OrderStatus.CONFIRMED.name(),
                OrderStatus.PROCESSING.name(),
                OrderStatus.COMPLETED.name(),
                OrderStatus.CANCELLED.name());
        statusCombo.setValue(ALL_TOKEN);

        searchField.setPrefWidth(260);
        searchField.setOnAction(e -> refreshTable());
        searchBtn.setOnAction(e -> refreshTable());
        statusCombo.setOnAction(e -> refreshTable());
        datePicker.setOnAction(e -> refreshTable());
        clearBtn.setOnAction(e -> {
            searchField.clear();
            statusCombo.setValue(ALL_TOKEN);
            datePicker.setValue(null);
            refreshTable();
        });
        refreshBtn.setOnAction(e -> refreshTable());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(UiStyles.SPACE_SM, listTitle, spacer, refreshBtn);
        header.setAlignment(Pos.CENTER_LEFT);

        FlowPane controls = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_SM,
                searchField, statusCombo, datePicker, searchBtn, clearBtn);
        ordersTable.getSelectionModel().selectedItemProperty().addListener((obs, o, sel) -> updateDetails(sel));

        listCard.getChildren().addAll(header, controls, ordersTable);
    }

    private void buildDetailsCard() {
        detailsLabel.setWrapText(true);
        confirmBtn.setOnAction(e -> executeTransition(Transition.CONFIRM));
        completeBtn.setOnAction(e -> executeTransition(Transition.COMPLETE));
        cancelBtn.setOnAction(e -> executeTransition(Transition.CANCEL));

        FlowPane actions = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_SM,
                confirmBtn, completeBtn, cancelBtn);
        detailsCard.getChildren().addAll(detailsTitle, detailsLabel, itemsTable, actions);
    }

    private enum Transition {
        CONFIRM, COMPLETE, CANCEL
    }

    private void executeTransition(Transition transition) {
        Order selected = ordersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("adm.common.selectRowFirst"));
            return;
        }
        if (transition == Transition.CANCEL && !UiComponents.confirmAction(
                context.tr("adm.common.confirmActionTitle"),
                context.tr("adm.orders.confirmCancel"),
                context.getPalette())) {
            return;
        }
        try {
            Order updated = switch (transition) {
                case CONFIRM -> controller.confirmOrder(selected.getOrderId());
                case COMPLETE -> controller.completeOrder(selected.getOrderId());
                case CANCEL -> controller.cancelOrder(selected.getOrderId());
            };
            refreshTable();
            selectById(updated.getOrderId());
            shell.showNotification(NotificationBar.Level.SUCCESS,
                    context.tr("adm.orders.updated") + updated.getOrderId());
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    private void selectById(int orderId) {
        for (Order o : ordersTable.getItems()) {
            if (o.getOrderId() == orderId) {
                ordersTable.getSelectionModel().select(o);
                updateDetails(o);
                return;
            }
        }
    }

    private void updateDetails(Order selected) {
        setupItemColumns();
        if (selected == null) {
            detailsLabel.setText(context.tr("adm.orders.selectPrompt"));
            itemsTable.getItems().clear();
            confirmBtn.setDisable(true);
            completeBtn.setDisable(true);
            cancelBtn.setDisable(true);
            return;
        }
        String paymentText = selected.isPaid()
                ? selected.getPaymentMethod() + " (" + selected.getPaymentReference() + ")"
                : context.tr("common.unpaid");
        detailsLabel.setText(String.format(
                context.tr("adm.orders.summaryFmt"),
                selected.getOrderId(),
                selected.getOrderDate().withNano(0).toString(),
                controller.resolveUserName(selected.getPatientId()),
                controller.resolvePharmacyName(selected.getPharmacyId()),
                selected.getStatus().name(),
                paymentText,
                selected.getTotalAmount().toPlainString()));
        itemsTable.setItems(FXCollections.observableArrayList(selected.getOrderItems()));
        confirmBtn.setDisable(selected.getStatus() != OrderStatus.PENDING);
        completeBtn.setDisable(selected.getStatus() != OrderStatus.PROCESSING);
        cancelBtn.setDisable(selected.getStatus() != OrderStatus.PENDING
                && selected.getStatus() != OrderStatus.CONFIRMED);
        applyThemeAndText();
    }

    public final void refreshTable() {
        OrderStatus status = ALL_TOKEN.equals(statusCombo.getValue()) || statusCombo.getValue() == null
                ? null : OrderStatus.valueOf(statusCombo.getValue());
        List<Order> rows = controller.searchOrders(searchField.getText(), status, datePicker.getValue());
        setupOrderColumns();
        ordersTable.setItems(FXCollections.observableArrayList(rows));
        updateDetails(ordersTable.getSelectionModel().getSelectedItem());
        applyThemeAndText();
    }

    @SuppressWarnings("unchecked")
    private void setupOrderColumns() {
        TableColumn<Order, Integer> idCol = new TableColumn<>(context.tr("col.id"));
        idCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getOrderId()));
        idCol.setMinWidth(55);
        idCol.setMaxWidth(75);

        TableColumn<Order, String> dateCol = new TableColumn<>(context.tr("col.date"));
        dateCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getOrderDate().toLocalDate().toString()));

        TableColumn<Order, String> patCol = new TableColumn<>(context.tr("col.patient"));
        patCol.setCellValueFactory(c -> new SimpleStringProperty(
                controller.resolveUserName(c.getValue().getPatientId())));

        TableColumn<Order, String> pharmCol = new TableColumn<>(context.tr("col.pharmacy"));
        pharmCol.setCellValueFactory(c -> new SimpleStringProperty(
                controller.resolvePharmacyName(c.getValue().getPharmacyId())));

        TableColumn<Order, String> statusCol = new TableColumn<>(context.tr("col.status"));
        statusCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getStatus().name()));

        TableColumn<Order, String> payCol = new TableColumn<>(context.tr("col.payment"));
        payCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().isPaid() ? c.getValue().getPaymentMethod() : "UNPAID"));

        TableColumn<Order, String> totalCol = new TableColumn<>(context.tr("col.total"));
        totalCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getTotalAmount().toPlainString()));

        ordersTable.getColumns().setAll(idCol, dateCol, patCol, pharmCol, statusCol, payCol, totalCol);
    }

    @SuppressWarnings("unchecked")
    private void setupItemColumns() {
        TableColumn<OrderItem, String> medCol = new TableColumn<>(context.tr("col.medicine"));
        medCol.setCellValueFactory(c -> new SimpleStringProperty(
                controller.resolveMedicineName(c.getValue().getMedicineId())));

        TableColumn<OrderItem, Integer> qtyCol = new TableColumn<>(context.tr("col.quantity"));
        qtyCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getQuantity()));

        TableColumn<OrderItem, String> unitCol = new TableColumn<>(context.tr("adm.inv.unitPrice"));
        unitCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getUnitPrice().toPlainString()));

        TableColumn<OrderItem, String> subCol = new TableColumn<>(context.tr("col.total"));
        subCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().calculateSubtotal().toPlainString()));

        itemsTable.getColumns().setAll(medCol, qtyCol, unitCol, subCol);
    }

    public void applyThemeAndText() {
        ThemePalette palette = context.getPalette();
        bannerContainer.getChildren().setAll(HealthcareCards.sectionBanner(
                context.tr("nav.adm.orders"),
                context.tr("adm.orders.searchPrompt"),
                AppIcons.IconType.ORDERS,
                ImageAssetManager.ILL_PHARMACY_DELIVERY,
                context.tr("hero.admin.badge"),
                BadgeTone.NAVY,
                palette
        ));
        UiComponents.styleCard(listCard, palette);
        listTitle.setText(context.tr("adm.orders.title"));
        listTitle.setGraphic(AppIcons.icon(AppIcons.IconType.ORDERS, 16, palette.getPrimary()));
        listTitle.setGraphicTextGap(8);
        listTitle.setFont(UiStyles.FONT_SUBTITLE);
        listTitle.setTextFill(palette.getTextPrimary());
        searchField.setPromptText(context.tr("adm.orders.searchPrompt"));
        UiComponents.styleTextInput(searchField, palette);
        UiComponents.styleComboBox(statusCombo, palette);
        UiComponents.styleDatePicker(datePicker, palette);
        searchBtn.setText(context.tr("common.search"));
        clearBtn.setText(context.tr("doc.appt.clearFilters"));
        refreshBtn.setText(context.tr("common.refresh"));
        UiComponents.stylePrimaryButton(searchBtn, palette);
        UiComponents.styleSecondaryButton(clearBtn, palette);
        UiComponents.styleSecondaryButton(refreshBtn, palette);
        setupOrderColumns();
        ordersTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.ILL_PHARMACY_DELIVERY, context.tr("adm.orders.title"),
                context.tr("common.noData"), palette));
        UiComponents.configureResponsiveTable(ordersTable, palette);

        UiComponents.styleCard(detailsCard, palette);
        detailsCard.setBorder(UiStyles.accentTopBorder(palette.getTeal(), palette.getBorder(), UiStyles.RADIUS_MD));
        detailsTitle.setText(context.tr("adm.orders.detailsTitle"));
        detailsTitle.setGraphic(AppIcons.icon(AppIcons.IconType.CHECK_CIRCLE, 16, palette.getTeal()));
        detailsTitle.setGraphicTextGap(8);
        detailsTitle.setFont(UiStyles.FONT_SUBTITLE);
        detailsTitle.setTextFill(palette.getTextPrimary());
        detailsLabel.setFont(UiStyles.FONT_BODY);
        detailsLabel.setTextFill(palette.getTextSecondary());
        setupItemColumns();
        itemsTable.setPlaceholder(UiComponents.emptyStatePane(
                AppIcons.IconType.EMPTY, context.tr("adm.orders.detailsTitle"),
                context.tr("common.noData"), palette));
        UiComponents.configureResponsiveTable(itemsTable, palette);

        confirmBtn.setText(context.tr("adm.orders.confirmBtn"));
        completeBtn.setText(context.tr("adm.orders.completeBtn"));
        cancelBtn.setText(context.tr("adm.orders.cancelBtn"));
        UiComponents.styleTealButton(confirmBtn, palette);
        UiComponents.styleSecondaryButton(completeBtn, palette);
        UiComponents.styleDangerButton(cancelBtn, palette);
    }

    public TextField getSearchFieldForTest() {
        return searchField;
    }

    public TableView<Order> getOrdersTableForTest() {
        return ordersTable;
    }

    public Button getConfirmBtnForTest() {
        return confirmBtn;
    }

    public Button getCancelBtnForTest() {
        return cancelBtn;
    }
}
