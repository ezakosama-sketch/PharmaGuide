package com.pharmaguide360.gui.views;

import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.gui.components.AppIcons;
import com.pharmaguide360.gui.components.HealthcareCards;
import com.pharmaguide360.gui.components.ImageAssetManager;
import com.pharmaguide360.gui.components.NotificationBar;
import com.pharmaguide360.gui.components.UiComponents;
import com.pharmaguide360.gui.components.UiComponents.BadgeTone;
import com.pharmaguide360.gui.controllers.AdminCatalogController;
import com.pharmaguide360.gui.theme.ThemePalette;
import com.pharmaguide360.gui.theme.UiStyles;
import com.pharmaguide360.medicines.ActiveIngredient;
import com.pharmaguide360.medicines.Disease;
import com.pharmaguide360.medicines.Medicine;
import java.util.List;
import java.util.stream.Collectors;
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
 * Administrator Medicine Catalog Management screen: search/filter medicines, inspect complete
 * catalog details, add new medicines, and update ingredients, diseases, side effects, and warnings.
 */
public class AdminMedicinesView extends VBox {
    private final AppContext context;
    private final AdminCatalogController controller;
    private final MainShellView shell;

    private final VBox bannerContainer = new VBox();
    private final VBox listCard = new VBox(UiStyles.SPACE_SM);
    private final Label listTitle = new Label();
    private final TextField searchField = new TextField();
    private final Button searchBtn = new Button();
    private final Button showAllBtn = new Button();
    private final Button refreshBtn = new Button();
    private final TableView<Medicine> medicinesTable = new TableView<>();

    private final VBox formCard = new VBox(UiStyles.SPACE_SM);
    private final VBox selectedMedCard = new VBox();
    private final Label formTitle = new Label();
    private final Label detailsLabel = new Label();
    private final TextField nameField = new TextField();
    private final TextField descField = new TextField();
    private final TextField dosageField = new TextField();
    private final TextField ingredientsField = new TextField();
    private final TextField diseasesField = new TextField();
    private final TextField sideEffectsField = new TextField();
    private final TextField warningsField = new TextField();
    private final Button addBtn = new Button();
    private final Button updateBtn = new Button();
    private final Button clearBtn = new Button();

    public AdminMedicinesView(AppContext context, AdminCatalogController controller, MainShellView shell) {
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
        searchField.setPrefWidth(280);
        searchField.setOnAction(e -> refreshTable());
        searchBtn.setOnAction(e -> refreshTable());
        showAllBtn.setOnAction(e -> {
            searchField.clear();
            refreshTable();
        });
        refreshBtn.setOnAction(e -> refreshTable());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(UiStyles.SPACE_SM, listTitle, spacer, refreshBtn);
        header.setAlignment(Pos.CENTER_LEFT);

        FlowPane controls = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_SM,
                searchField, searchBtn, showAllBtn);
        medicinesTable.getSelectionModel().selectedItemProperty().addListener((obs, o, sel) -> populateForm(sel));

        listCard.getChildren().addAll(header, controls, medicinesTable);
    }

    private void buildFormCard() {
        detailsLabel.setWrapText(true);
        nameField.setPrefWidth(200);
        descField.setPrefWidth(260);
        dosageField.setPrefWidth(240);
        ingredientsField.setPrefWidth(260);
        diseasesField.setPrefWidth(260);
        sideEffectsField.setPrefWidth(260);
        warningsField.setPrefWidth(260);

        addBtn.setOnAction(e -> handleAdd());
        updateBtn.setOnAction(e -> handleUpdate());
        clearBtn.setOnAction(e -> clearForm());

        FlowPane fields = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_SM,
                nameField, descField, dosageField, ingredientsField,
                diseasesField, sideEffectsField, warningsField);
        FlowPane actions = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_SM,
                addBtn, updateBtn, clearBtn);
        formCard.getChildren().addAll(formTitle, selectedMedCard, detailsLabel, fields, actions);
    }

    private void handleAdd() {
        try {
            Medicine created = controller.addMedicine(
                    nameField.getText(), descField.getText(), dosageField.getText(),
                    ingredientsField.getText(), diseasesField.getText(),
                    sideEffectsField.getText(), warningsField.getText());
            refreshTable();
            selectById(created.getMedicineId());
            shell.showNotification(NotificationBar.Level.SUCCESS,
                    context.tr("adm.meds.added") + created.getMedicineId());
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    private void handleUpdate() {
        Medicine sel = medicinesTable.getSelectionModel().getSelectedItem();
        if (sel == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("adm.common.selectRowFirst"));
            return;
        }
        try {
            Medicine updated = controller.updateMedicine(
                    sel.getMedicineId(), nameField.getText(), descField.getText(), dosageField.getText(),
                    ingredientsField.getText(), diseasesField.getText(),
                    sideEffectsField.getText(), warningsField.getText());
            refreshTable();
            selectById(updated.getMedicineId());
            shell.showNotification(NotificationBar.Level.SUCCESS,
                    context.tr("adm.meds.updated") + updated.getMedicineId());
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    private void clearForm() {
        medicinesTable.getSelectionModel().clearSelection();
        selectedMedCard.getChildren().clear();
        detailsLabel.setText("");
        nameField.clear();
        descField.clear();
        dosageField.clear();
        ingredientsField.clear();
        diseasesField.clear();
        sideEffectsField.clear();
        warningsField.clear();
        updateBtn.setDisable(true);
    }

    private void selectById(int medicineId) {
        for (Medicine m : medicinesTable.getItems()) {
            if (m.getMedicineId() == medicineId) {
                medicinesTable.getSelectionModel().select(m);
                populateForm(m);
                return;
            }
        }
    }

    private void populateForm(Medicine m) {
        if (m == null) {
            selectedMedCard.getChildren().clear();
            detailsLabel.setText("");
            updateBtn.setDisable(true);
            return;
        }
        selectedMedCard.getChildren().setAll(HealthcareCards.medicineCard(
                m, null, context.getLanguage(), context.getPalette(), null));
        detailsLabel.setText(m.getMedicineInfo());
        nameField.setText(m.getName());
        descField.setText(m.getDescription());
        dosageField.setText(m.getDosageInformation());
        ingredientsField.setText(m.getActiveIngredients().stream()
                .map(ActiveIngredient::getName).collect(Collectors.joining(", ")));
        diseasesField.setText(m.getRelatedDiseases().stream()
                .map(Disease::getName).collect(Collectors.joining(", ")));
        sideEffectsField.setText(String.join(", ", m.getSideEffects()));
        warningsField.setText(String.join(", ", m.getWarnings()));
        updateBtn.setDisable(false);
    }

    public final void refreshTable() {
        List<Medicine> rows = controller.searchMedicines(searchField.getText());
        setupColumns();
        medicinesTable.setItems(FXCollections.observableArrayList(rows));
        populateForm(medicinesTable.getSelectionModel().getSelectedItem());
        applyThemeAndText();
    }

    @SuppressWarnings("unchecked")
    private void setupColumns() {
        TableColumn<Medicine, Integer> idCol = new TableColumn<>(context.tr("col.id"));
        idCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getMedicineId()));
        idCol.setMinWidth(55);
        idCol.setMaxWidth(75);

        TableColumn<Medicine, String> nameCol = new TableColumn<>(context.tr("col.name"));
        nameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getName()));

        TableColumn<Medicine, String> ingCol = new TableColumn<>(context.tr("med.col.ingredients"));
        ingCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getActiveIngredients().stream()
                        .map(ActiveIngredient::getName)
                        .collect(Collectors.joining(", "))));

        TableColumn<Medicine, String> disCol = new TableColumn<>(context.tr("med.col.diseases"));
        disCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getRelatedDiseases().stream()
                        .map(Disease::getName)
                        .collect(Collectors.joining(", "))));

        TableColumn<Medicine, String> dosageCol = new TableColumn<>(context.tr("adm.meds.dosageInfo"));
        dosageCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getDosageInformation()));

        medicinesTable.getColumns().setAll(idCol, nameCol, ingCol, disCol, dosageCol);
    }

    public void applyThemeAndText() {
        ThemePalette palette = context.getPalette();
        bannerContainer.getChildren().setAll(HealthcareCards.sectionBanner(
                context.tr("nav.adm.medicines"),
                context.tr("adm.meds.searchPrompt"),
                AppIcons.IconType.MEDICINE,
                ImageAssetManager.MED_CARDIO,
                context.tr("hero.admin.badge"),
                BadgeTone.NAVY,
                palette
        ));
        UiComponents.styleCard(listCard, palette);
        listTitle.setText(context.tr("adm.meds.title"));
        listTitle.setGraphic(AppIcons.icon(AppIcons.IconType.MEDICINE, 16, palette.getPrimary()));
        listTitle.setGraphicTextGap(8);
        listTitle.setFont(UiStyles.FONT_SUBTITLE);
        listTitle.setTextFill(palette.getTextPrimary());
        searchField.setPromptText(context.tr("adm.meds.searchPrompt"));
        UiComponents.styleTextInput(searchField, palette);
        searchBtn.setText(context.tr("common.search"));
        showAllBtn.setText(context.tr("common.showAll"));
        refreshBtn.setText(context.tr("common.refresh"));
        UiComponents.stylePrimaryButton(searchBtn, palette);
        UiComponents.styleSecondaryButton(showAllBtn, palette);
        UiComponents.styleSecondaryButton(refreshBtn, palette);
        setupColumns();
        medicinesTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.MED_ANALGESIC, context.tr("adm.meds.title"),
                context.tr("common.noData"), palette));
        UiComponents.configureResponsiveTable(medicinesTable, palette);
        Medicine selectedMed = medicinesTable.getSelectionModel().getSelectedItem();
        if (selectedMed != null) {
            selectedMedCard.getChildren().setAll(HealthcareCards.medicineCard(
                    selectedMed, null, context.getLanguage(), palette, null));
        } else {
            selectedMedCard.getChildren().clear();
        }

        UiComponents.styleCard(formCard, palette);
        formCard.setBorder(UiStyles.accentTopBorder(palette.getTeal(), palette.getBorder(), UiStyles.RADIUS_MD));
        formTitle.setText(context.tr("adm.meds.formTitle"));
        formTitle.setGraphic(AppIcons.icon(AppIcons.IconType.MEDICINE, 16, palette.getTeal()));
        formTitle.setGraphicTextGap(8);
        formTitle.setFont(UiStyles.FONT_SUBTITLE);
        formTitle.setTextFill(palette.getTextPrimary());
        detailsLabel.setFont(UiStyles.FONT_SMALL);
        detailsLabel.setTextFill(palette.getTextSecondary());
        nameField.setPromptText(context.tr("adm.meds.name"));
        descField.setPromptText(context.tr("adm.meds.desc"));
        dosageField.setPromptText(context.tr("adm.meds.dosageInfo"));
        ingredientsField.setPromptText(context.tr("adm.meds.ingredients"));
        diseasesField.setPromptText(context.tr("adm.meds.diseases"));
        sideEffectsField.setPromptText(context.tr("adm.meds.sideEffects"));
        warningsField.setPromptText(context.tr("adm.meds.warnings"));
        UiComponents.styleTextInput(nameField, palette);
        UiComponents.styleTextInput(descField, palette);
        UiComponents.styleTextInput(dosageField, palette);
        UiComponents.styleTextInput(ingredientsField, palette);
        UiComponents.styleTextInput(diseasesField, palette);
        UiComponents.styleTextInput(sideEffectsField, palette);
        UiComponents.styleTextInput(warningsField, palette);
        addBtn.setText(context.tr("adm.meds.addBtn"));
        updateBtn.setText(context.tr("adm.meds.updateBtn"));
        clearBtn.setText(context.tr("common.clear"));
        UiComponents.styleTealButton(addBtn, palette);
        UiComponents.styleSecondaryButton(updateBtn, palette);
        UiComponents.styleSecondaryButton(clearBtn, palette);
    }

    public TextField getSearchFieldForTest() {
        return searchField;
    }

    public TableView<Medicine> getMedicinesTableForTest() {
        return medicinesTable;
    }

    public TextField getNameFieldForTest() {
        return nameField;
    }

    public TextField getIngredientsFieldForTest() {
        return ingredientsField;
    }

    public Button getAddBtnForTest() {
        return addBtn;
    }

    public Button getUpdateBtnForTest() {
        return updateBtn;
    }
}
