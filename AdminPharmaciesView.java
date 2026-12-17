package com.pharmaguide360.gui.views;

import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.gui.components.AppIcons;
import com.pharmaguide360.gui.components.HealthcareCards;
import com.pharmaguide360.gui.components.ImageAssetManager;
import com.pharmaguide360.gui.components.NotificationBar;
import com.pharmaguide360.gui.components.UiComponents;
import com.pharmaguide360.gui.components.UiComponents.BadgeTone;
import com.pharmaguide360.gui.controllers.AdminPharmacyOperationsController;
import com.pharmaguide360.gui.controllers.AdminPharmacyOperationsController.PharmacySummary;
import com.pharmaguide360.gui.theme.ThemePalette;
import com.pharmaguide360.gui.theme.UiStyles;
import com.pharmaguide360.pharmacy.Pharmacy;
import java.util.List;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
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
 * Administrator Pharmacy Management screen: list/search pharmacies, inspect inventory and
 * order summaries, register or update pharmacies, and activate/deactivate safely.
 */
public class AdminPharmaciesView extends VBox {
    private final AppContext context;
    private final AdminPharmacyOperationsController controller;
    private final MainShellView shell;

    private final VBox bannerContainer = new VBox();
    private final VBox listCard = new VBox(UiStyles.SPACE_SM);
    private final Label listTitle = new Label();
    private final TextField searchField = new TextField();
    private final Button searchBtn = new Button();
    private final Button refreshBtn = new Button();
    private final FlowPane pharmacyCardsPane = new FlowPane(UiStyles.SPACE_MD, UiStyles.SPACE_MD);
    private final TableView<PharmacySummary> pharmaciesTable = new TableView<>();

    private final VBox formCard = new VBox(UiStyles.SPACE_SM);
    private final Label formTitle = new Label();
    private final Label summaryLabel = new Label();
    private final TextField nameField = new TextField();
    private final TextField addressField = new TextField();
    private final TextField phoneField = new TextField();
    private final Button addBtn = new Button();
    private final Button updateBtn = new Button();
    private final Button toggleBtn = new Button();

    public AdminPharmaciesView(AppContext context, AdminPharmacyOperationsController controller,
                               MainShellView shell) {
        this.context = context;
        this.controller = controller;
        this.shell = shell;
        setSpacing(UiStyles.SPACE_MD);

        buildListCard();
        buildFormCard();

        getChildren().addAll(bannerContainer, listCard, formCard);
        refreshTable();
    }

    private void buildListCard() {
        searchField.setPrefWidth(260);
        searchBtn.setOnAction(e -> refreshTable());
        refreshBtn.setOnAction(e -> refreshTable());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(UiStyles.SPACE_SM, listTitle, spacer, refreshBtn);
        header.setAlignment(Pos.CENTER_LEFT);

        HBox filterRow = new HBox(UiStyles.SPACE_SM, searchField, searchBtn);
        pharmaciesTable.getSelectionModel().selectedItemProperty().addListener((obs, o, sel) -> populateForm(sel));

        listCard.getChildren().addAll(header, filterRow, pharmacyCardsPane, pharmaciesTable);
    }

    private void buildFormCard() {
        summaryLabel.setWrapText(true);
        nameField.setPrefWidth(190);
        addressField.setPrefWidth(240);
        phoneField.setPrefWidth(160);

        addBtn.setOnAction(e -> handleAdd());
        updateBtn.setOnAction(e -> handleUpdate());
        toggleBtn.setOnAction(e -> handleToggle());

        FlowPane row = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_SM,
                nameField, addressField, phoneField, addBtn, updateBtn, toggleBtn);
        formCard.getChildren().addAll(formTitle, summaryLabel, row);
    }

    private void handleAdd() {
        try {
            Pharmacy created = controller.addPharmacy(
                    nameField.getText(), addressField.getText(), phoneField.getText());
            nameField.clear();
            addressField.clear();
            phoneField.clear();
            refreshTable();
            selectById(created.getPharmacyId());
            shell.showNotification(NotificationBar.Level.SUCCESS,
                    context.tr("adm.pharm.added") + created.getPharmacyId());
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    private void handleUpdate() {
        PharmacySummary sel = pharmaciesTable.getSelectionModel().getSelectedItem();
        if (sel == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("adm.common.selectRowFirst"));
            return;
        }
        try {
            Pharmacy updated = controller.updatePharmacy(
                    sel.pharmacy().getPharmacyId(), nameField.getText(), addressField.getText(), phoneField.getText());
            refreshTable();
            selectById(updated.getPharmacyId());
            shell.showNotification(NotificationBar.Level.SUCCESS,
                    context.tr("adm.pharm.updated") + updated.getPharmacyId());
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    private void handleToggle() {
        PharmacySummary sel = pharmaciesTable.getSelectionModel().getSelectedItem();
        if (sel == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("adm.common.selectRowFirst"));
            return;
        }
        boolean targetActive = !sel.pharmacy().isActive();
        if (!targetActive && !UiComponents.confirmAction(
                context.tr("adm.common.confirmActionTitle"),
                context.tr("adm.pharm.confirmToggle"),
                context.getPalette())) {
            return;
        }
        try {
            controller.setPharmacyActive(sel.pharmacy().getPharmacyId(), targetActive);
            refreshTable();
            selectById(sel.pharmacy().getPharmacyId());
            shell.showNotification(NotificationBar.Level.SUCCESS,
                    context.tr("adm.pharm.updated") + sel.pharmacy().getPharmacyId());
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    private void selectById(int id) {
        for (PharmacySummary row : pharmaciesTable.getItems()) {
            if (row.pharmacy().getPharmacyId() == id) {
                pharmaciesTable.getSelectionModel().select(row);
                populateForm(row);
                return;
            }
        }
    }

    private void populateForm(PharmacySummary sel) {
        if (sel == null) {
            summaryLabel.setText(context.tr("adm.pharm.statsTitle"));
            updateBtn.setDisable(true);
            toggleBtn.setDisable(true);
            return;
        }
        Pharmacy p = sel.pharmacy();
        nameField.setText(p.getName());
        addressField.setText(p.getAddress());
        phoneField.setText(p.getPhone());
        summaryLabel.setText("#" + p.getPharmacyId() + " | " + p.getName()
                + " | Items: " + sel.inventoryCount()
                + " | Low stock: " + sel.lowStockCount()
                + " | Orders: " + sel.orderCount()
                + " | Paid revenue: $" + sel.paidRevenue());
        updateBtn.setDisable(false);
        toggleBtn.setDisable(false);
    }

    public final void refreshTable() {
        List<PharmacySummary> rows = controller.searchPharmacies(searchField.getText());
        setupColumns();
        pharmaciesTable.setItems(FXCollections.observableArrayList(rows));
        populateForm(pharmaciesTable.getSelectionModel().getSelectedItem());
        applyThemeAndText();
    }

    @SuppressWarnings("unchecked")
    private void setupColumns() {
        TableColumn<PharmacySummary, Integer> idCol = new TableColumn<>(context.tr("col.id"));
        idCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().pharmacy().getPharmacyId()));
        idCol.setMinWidth(55);
        idCol.setMaxWidth(75);

        TableColumn<PharmacySummary, String> nameCol = new TableColumn<>(context.tr("col.name"));
        nameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().pharmacy().getName()));

        TableColumn<PharmacySummary, String> addrCol = new TableColumn<>(context.tr("adm.pharm.address"));
        addrCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().pharmacy().getAddress()));

        TableColumn<PharmacySummary, String> phoneCol = new TableColumn<>(context.tr("adm.pharm.phone"));
        phoneCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().pharmacy().getPhone()));

        TableColumn<PharmacySummary, Integer> itemsCol = new TableColumn<>(context.tr("col.items"));
        itemsCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().inventoryCount()));

        TableColumn<PharmacySummary, Integer> ordersCol = new TableColumn<>(context.tr("admin.stat.orders"));
        ordersCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().orderCount()));

        TableColumn<PharmacySummary, String> statusCol = new TableColumn<>(context.tr("col.active"));
        statusCol.setCellValueFactory(c -> new SimpleStringProperty(
                context.tr(c.getValue().pharmacy().isActive() ? "common.active" : "common.inactive")));

        pharmaciesTable.getColumns().setAll(idCol, nameCol, addrCol, phoneCol, itemsCol, ordersCol, statusCol);
    }

    public void applyThemeAndText() {
        ThemePalette palette = context.getPalette();
        bannerContainer.getChildren().setAll(HealthcareCards.sectionBanner(
                context.tr("nav.adm.pharmacies"),
                context.tr("adm.pharm.searchPrompt"),
                AppIcons.IconType.PHARMACY,
                ImageAssetManager.PHARM_MEDHUB,
                context.tr("hero.admin.badge"),
                BadgeTone.NAVY,
                palette
        ));
        UiComponents.styleCard(listCard, palette);
        pharmacyCardsPane.getChildren().clear();
        if (pharmaciesTable.getItems() != null) {
            for (PharmacySummary sum : pharmaciesTable.getItems()) {
                pharmacyCardsPane.getChildren().add(HealthcareCards.pharmacyCard(
                        sum.pharmacy(), context.getLanguage(), palette, () -> {
                            pharmaciesTable.getSelectionModel().select(sum);
                            pharmaciesTable.scrollTo(sum);
                        }));
            }
        }
        listTitle.setText(context.tr("adm.pharm.title"));
        listTitle.setGraphic(AppIcons.icon(AppIcons.IconType.PHARMACY, 16, palette.getPrimary()));
        listTitle.setGraphicTextGap(8);
        listTitle.setFont(UiStyles.FONT_SUBTITLE);
        listTitle.setTextFill(palette.getTextPrimary());
        searchField.setPromptText(context.tr("adm.pharm.searchPrompt"));
        UiComponents.styleTextInput(searchField, palette);
        searchBtn.setText(context.tr("common.search"));
        refreshBtn.setText(context.tr("common.refresh"));
        UiComponents.stylePrimaryButton(searchBtn, palette);
        UiComponents.styleSecondaryButton(refreshBtn, palette);
        setupColumns();
        pharmaciesTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.PHARM_SHIFA, context.tr("adm.pharm.title"),
                context.tr("common.noData"), palette));
        UiComponents.configureResponsiveTable(pharmaciesTable, palette);

        UiComponents.styleCard(formCard, palette);
        formCard.setBorder(UiStyles.accentTopBorder(palette.getTeal(), palette.getBorder(), UiStyles.RADIUS_MD));
        formTitle.setText(context.tr("adm.pharm.formTitle"));
        formTitle.setGraphic(AppIcons.icon(AppIcons.IconType.PHARMACY, 16, palette.getTeal()));
        formTitle.setGraphicTextGap(8);
        formTitle.setFont(UiStyles.FONT_SUBTITLE);
        formTitle.setTextFill(palette.getTextPrimary());
        summaryLabel.setFont(UiStyles.FONT_BODY);
        summaryLabel.setTextFill(palette.getTextSecondary());
        nameField.setPromptText(context.tr("col.name"));
        addressField.setPromptText(context.tr("adm.pharm.address"));
        phoneField.setPromptText(context.tr("adm.pharm.phone"));
        UiComponents.styleTextInput(nameField, palette);
        UiComponents.styleTextInput(addressField, palette);
        UiComponents.styleTextInput(phoneField, palette);
        addBtn.setText(context.tr("adm.pharm.addBtn"));
        updateBtn.setText(context.tr("adm.pharm.updateBtn"));
        toggleBtn.setText(context.tr("adm.pharm.toggleBtn"));
        UiComponents.styleTealButton(addBtn, palette);
        UiComponents.styleSecondaryButton(updateBtn, palette);
        UiComponents.styleDangerButton(toggleBtn, palette);
    }

    public TableView<PharmacySummary> getPharmaciesTableForTest() {
        return pharmaciesTable;
    }

    public TextField getNameFieldForTest() {
        return nameField;
    }

    public TextField getAddressFieldForTest() {
        return addressField;
    }

    public TextField getPhoneFieldForTest() {
        return phoneField;
    }

    public Button getAddBtnForTest() {
        return addBtn;
    }
}
