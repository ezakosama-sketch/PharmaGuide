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
import com.pharmaguide360.medicines.Medicine;
import com.pharmaguide360.pharmacy.InventoryItem;
import com.pharmaguide360.pharmacy.Pharmacy;
import com.pharmaguide360.utilities.InputValidator;
import java.math.BigDecimal;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Administrator Inventory Management screen: select a pharmacy, filter stock/low-stock items,
 * add or update quantities/prices, and safely remove entries (enforcing active-order rules).
 */
public class AdminInventoryView extends VBox {
    private final AppContext context;
    private final AdminPharmacyOperationsController controller;
    private final MainShellView shell;

    private final VBox bannerContainer = new VBox();
    private final VBox inventoryCard = new VBox(UiStyles.SPACE_SM);
    private final Label titleLabel = new Label();
    private final ComboBox<Pharmacy> pharmacyCombo = new ComboBox<>();
    private final TextField searchField = new TextField();
    private final CheckBox lowStockCheck = new CheckBox();
    private final Button searchBtn = new Button();
    private final Button refreshBtn = new Button();
    private final TableView<InventoryItem> inventoryTable = new TableView<>();

    private final VBox formCard = new VBox(UiStyles.SPACE_SM);
    private final ComboBox<Medicine> medicineCombo = new ComboBox<>();
    private final TextField qtyField = new TextField();
    private final TextField priceField = new TextField();
    private final TextField minStockField = new TextField();
    private final Button saveBtn = new Button();
    private final Button removeBtn = new Button();

    public AdminInventoryView(AppContext context, AdminPharmacyOperationsController controller,
                              MainShellView shell) {
        this.context = context;
        this.controller = controller;
        this.shell = shell;
        setSpacing(UiStyles.SPACE_MD);

        buildInventoryCard();
        buildFormCard();

        getChildren().addAll(bannerContainer, inventoryCard, formCard);
        refreshAll();
    }

    private void buildInventoryCard() {
        pharmacyCombo.setPrefWidth(260);
        pharmacyCombo.setCellFactory(lv -> pharmacyCell());
        pharmacyCombo.setButtonCell(pharmacyCell());
        pharmacyCombo.setOnAction(e -> refreshInventory());

        searchField.setPrefWidth(220);
        searchBtn.setOnAction(e -> refreshInventory());
        lowStockCheck.setOnAction(e -> refreshInventory());
        refreshBtn.setOnAction(e -> refreshAll());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(UiStyles.SPACE_SM, titleLabel, spacer, refreshBtn);
        header.setAlignment(Pos.CENTER_LEFT);

        FlowPane controls = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_SM,
                pharmacyCombo, searchField, lowStockCheck, searchBtn);
        controls.setAlignment(Pos.CENTER_LEFT);

        inventoryTable.getSelectionModel().selectedItemProperty().addListener((obs, o, sel) -> {
            if (sel != null) {
                for (Medicine m : medicineCombo.getItems()) {
                    if (m.getMedicineId() == sel.getMedicineId()) {
                        medicineCombo.setValue(m);
                        break;
                    }
                }
                qtyField.setText(String.valueOf(sel.getQuantity()));
                priceField.setText(sel.getPrice().toPlainString());
                minStockField.setText(String.valueOf(sel.getMinimumStock()));
            }
        });

        inventoryCard.getChildren().addAll(header, controls, inventoryTable);
    }

    private ListCell<Pharmacy> pharmacyCell() {
        return new ListCell<>() {
            @Override
            protected void updateItem(Pharmacy item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : "#" + item.getPharmacyId() + " - " + item.getName());
            }
        };
    }

    private ListCell<Medicine> medicineCell() {
        return new ListCell<>() {
            @Override
            protected void updateItem(Medicine item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : "#" + item.getMedicineId() + " - " + item.getName());
            }
        };
    }

    private void buildFormCard() {
        medicineCombo.setPrefWidth(240);
        medicineCombo.setCellFactory(lv -> medicineCell());
        medicineCombo.setButtonCell(medicineCell());
        qtyField.setPrefWidth(100);
        priceField.setPrefWidth(110);
        minStockField.setPrefWidth(110);

        saveBtn.setOnAction(e -> handleSaveLine());
        removeBtn.setOnAction(e -> handleRemoveLine());

        FlowPane form = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_SM,
                medicineCombo, qtyField, priceField, minStockField, saveBtn, removeBtn);
        formCard.getChildren().add(form);
    }

    private void handleSaveLine() {
        Pharmacy pharmacy = pharmacyCombo.getValue();
        Medicine medicine = medicineCombo.getValue();
        if (pharmacy == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("adm.inv.selectPharmacy"));
            return;
        }
        if (medicine == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("adm.inv.selectMed"));
            return;
        }
        try {
            int qty = InputValidator.parseInt(context.tr("col.quantity"), qtyField.getText());
            int min = InputValidator.parseInt(context.tr("col.minStock"), minStockField.getText());
            BigDecimal price = InputValidator.parseMoney(context.tr("adm.inv.unitPrice"), priceField.getText());
            controller.saveInventoryLine(pharmacy.getPharmacyId(), medicine.getMedicineId(), qty, price, min);
            refreshInventory();
            shell.showNotification(NotificationBar.Level.SUCCESS,
                    context.tr("adm.inv.saved") + medicine.getMedicineId());
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    private void handleRemoveLine() {
        Pharmacy pharmacy = pharmacyCombo.getValue();
        InventoryItem selected = inventoryTable.getSelectionModel().getSelectedItem();
        if (pharmacy == null || selected == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("adm.common.selectRowFirst"));
            return;
        }
        if (!UiComponents.confirmAction(
                context.tr("adm.common.confirmActionTitle"),
                context.tr("adm.inv.confirmRemove"),
                context.getPalette())) {
            return;
        }
        try {
            controller.removeInventoryLine(pharmacy.getPharmacyId(), selected.getMedicineId());
            refreshInventory();
            shell.showNotification(NotificationBar.Level.SUCCESS, context.tr("adm.inv.removed"));
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    public final void refreshAll() {
        Pharmacy prev = pharmacyCombo.getValue();
        var pharmacies = controller.getAllPharmacies();
        pharmacyCombo.setItems(FXCollections.observableArrayList(pharmacies));
        if (!pharmacies.isEmpty()) {
            Pharmacy sel = prev == null ? pharmacies.get(0) : pharmacies.stream()
                    .filter(p -> p.getPharmacyId() == prev.getPharmacyId())
                    .findFirst().orElse(pharmacies.get(0));
            pharmacyCombo.setValue(sel);
        }
        var meds = controller.getAllMedicines();
        medicineCombo.setItems(FXCollections.observableArrayList(meds));
        if (!meds.isEmpty() && medicineCombo.getValue() == null) {
            medicineCombo.setValue(meds.get(0));
        }
        refreshInventory();
    }

    private void refreshInventory() {
        setupColumns();
        Pharmacy pharmacy = pharmacyCombo.getValue();
        if (pharmacy == null) {
            inventoryTable.getItems().clear();
        } else {
            inventoryTable.setItems(FXCollections.observableArrayList(
                    controller.getInventory(pharmacy.getPharmacyId(),
                            searchField.getText(), lowStockCheck.isSelected())));
        }
        applyThemeAndText();
    }

    @SuppressWarnings("unchecked")
    private void setupColumns() {
        TableColumn<InventoryItem, Integer> idCol = new TableColumn<>(context.tr("col.id"));
        idCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getMedicineId()));
        idCol.setMinWidth(55);
        idCol.setMaxWidth(75);

        TableColumn<InventoryItem, String> medCol = new TableColumn<>(context.tr("col.medicine"));
        medCol.setCellValueFactory(c -> new SimpleStringProperty(
                controller.resolveMedicineName(c.getValue().getMedicineId())));

        TableColumn<InventoryItem, String> ingCol = new TableColumn<>(context.tr("med.col.ingredients"));
        ingCol.setCellValueFactory(c -> new SimpleStringProperty(
                controller.resolveMedicineIngredients(c.getValue().getMedicineId())));

        TableColumn<InventoryItem, Integer> qtyCol = new TableColumn<>(context.tr("col.quantity"));
        qtyCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getQuantity()));

        TableColumn<InventoryItem, String> priceCol = new TableColumn<>(context.tr("adm.inv.unitPrice"));
        priceCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPrice().toPlainString()));

        TableColumn<InventoryItem, Integer> minCol = new TableColumn<>(context.tr("col.minStock"));
        minCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getMinimumStock()));

        TableColumn<InventoryItem, String> lowCol = new TableColumn<>(context.tr("admin.stat.lowStock"));
        lowCol.setCellValueFactory(c -> new SimpleStringProperty(
                context.tr(c.getValue().isLowStock() ? "common.yes" : "common.no")));

        inventoryTable.getColumns().setAll(idCol, medCol, ingCol, qtyCol, priceCol, minCol, lowCol);
    }

    public void applyThemeAndText() {
        ThemePalette palette = context.getPalette();
        bannerContainer.getChildren().setAll(HealthcareCards.sectionBanner(
                context.tr("nav.adm.inventory"),
                context.tr("adm.inv.searchPrompt"),
                AppIcons.IconType.INVENTORY,
                ImageAssetManager.PHARM_CRESCENT,
                context.tr("hero.admin.badge"),
                BadgeTone.NAVY,
                palette
        ));
        UiComponents.styleCard(inventoryCard, palette);
        titleLabel.setText(context.tr("adm.inv.title"));
        titleLabel.setGraphic(AppIcons.icon(AppIcons.IconType.INVENTORY, 16, palette.getPrimary()));
        titleLabel.setGraphicTextGap(8);
        titleLabel.setFont(UiStyles.FONT_SUBTITLE);
        titleLabel.setTextFill(palette.getTextPrimary());
        pharmacyCombo.setPromptText(context.tr("adm.inv.selectPharmacy"));
        UiComponents.styleComboBox(pharmacyCombo, palette);
        searchField.setPromptText(context.tr("adm.inv.searchPrompt"));
        UiComponents.styleTextInput(searchField, palette);
        lowStockCheck.setText(context.tr("adm.inv.lowStockOnly"));
        UiComponents.styleCheckBox(lowStockCheck, palette);
        searchBtn.setText(context.tr("common.search"));
        refreshBtn.setText(context.tr("common.refresh"));
        UiComponents.stylePrimaryButton(searchBtn, palette);
        UiComponents.styleSecondaryButton(refreshBtn, palette);
        setupColumns();
        inventoryTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.MED_NSAID, context.tr("adm.inv.title"),
                context.tr("common.noData"), palette));
        UiComponents.configureResponsiveTable(inventoryTable, palette);

        UiComponents.styleCard(formCard, palette);
        formCard.setBorder(UiStyles.accentTopBorder(palette.getTeal(), palette.getBorder(), UiStyles.RADIUS_MD));
        medicineCombo.setPromptText(context.tr("adm.inv.selectMed"));
        UiComponents.styleComboBox(medicineCombo, palette);
        qtyField.setPromptText(context.tr("col.quantity"));
        priceField.setPromptText(context.tr("adm.inv.unitPrice"));
        minStockField.setPromptText(context.tr("col.minStock"));
        UiComponents.styleTextInput(qtyField, palette);
        UiComponents.styleTextInput(priceField, palette);
        UiComponents.styleTextInput(minStockField, palette);
        saveBtn.setText(context.tr("adm.inv.saveBtn"));
        removeBtn.setText(context.tr("adm.inv.removeBtn"));
        UiComponents.styleTealButton(saveBtn, palette);
        UiComponents.styleDangerButton(removeBtn, palette);
    }

    public TableView<InventoryItem> getInventoryTableForTest() {
        return inventoryTable;
    }

    public TextField getQtyFieldForTest() {
        return qtyField;
    }

    public TextField getPriceFieldForTest() {
        return priceField;
    }

    public TextField getMinStockFieldForTest() {
        return minStockField;
    }

    public Button getSaveBtnForTest() {
        return saveBtn;
    }

    public Button getRemoveBtnForTest() {
        return removeBtn;
    }
}
