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
import com.pharmaguide360.medicines.DrugInteraction;
import java.util.List;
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
 * Administrator Drug Interaction & Safety Rules Management screen: manage stored interaction rules
 * used directly by {@link com.pharmaguide360.intelligence.SafetyIntelligenceEngine} while
 * preserving rule-source traceability.
 */
public class AdminSafetyRulesView extends VBox {
    private final AppContext context;
    private final AdminCatalogController controller;
    private final MainShellView shell;

    private final VBox bannerContainer = new VBox();
    private final VBox listCard = new VBox(UiStyles.SPACE_SM);
    private final Label titleLabel = new Label();
    private final Label noticeLabel = new Label();
    private final TextField searchField = new TextField();
    private final Button searchBtn = new Button();
    private final Button refreshBtn = new Button();
    private final TableView<DrugInteraction> rulesTable = new TableView<>();

    private final VBox formCard = new VBox(UiStyles.SPACE_SM);
    private final ComboBox<ActiveIngredient> firstIngCombo = new ComboBox<>();
    private final ComboBox<ActiveIngredient> secondIngCombo = new ComboBox<>();
    private final ComboBox<String> severityCombo = new ComboBox<>();
    private final TextField descField = new TextField();
    private final TextField sourceField = new TextField();
    private final CheckBox activeCheck = new CheckBox();
    private final Button addBtn = new Button();
    private final Button updateBtn = new Button();
    private final Button removeBtn = new Button();

    public AdminSafetyRulesView(AppContext context, AdminCatalogController controller, MainShellView shell) {
        this.context = context;
        this.controller = controller;
        this.shell = shell;
        setSpacing(UiStyles.SPACE_MD);

        buildListCard();
        buildFormCard();

        getChildren().addAll(bannerContainer, listCard, formCard);
        refreshAll();
    }

    private void buildListCard() {
        noticeLabel.setWrapText(true);
        searchField.setPrefWidth(280);
        searchBtn.setOnAction(e -> refreshRules());
        refreshBtn.setOnAction(e -> refreshAll());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(UiStyles.SPACE_SM, titleLabel, spacer, refreshBtn);
        header.setAlignment(Pos.CENTER_LEFT);

        HBox filterBar = new HBox(UiStyles.SPACE_SM, searchField, searchBtn);
        rulesTable.getSelectionModel().selectedItemProperty().addListener((obs, o, sel) -> populateForm(sel));

        listCard.getChildren().addAll(header, noticeLabel, filterBar, rulesTable);
    }

    private ListCell<ActiveIngredient> ingredientCell() {
        return new ListCell<>() {
            @Override
            protected void updateItem(ActiveIngredient item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : "#" + item.getIngredientId() + " - " + item.getName());
            }
        };
    }

    private void buildFormCard() {
        firstIngCombo.setPrefWidth(200);
        secondIngCombo.setPrefWidth(200);
        firstIngCombo.setCellFactory(lv -> ingredientCell());
        firstIngCombo.setButtonCell(ingredientCell());
        secondIngCombo.setCellFactory(lv -> ingredientCell());
        secondIngCombo.setButtonCell(ingredientCell());

        severityCombo.getItems().setAll("LOW", "MODERATE", "HIGH");
        severityCombo.setValue("MODERATE");
        activeCheck.setSelected(true);

        descField.setPrefWidth(280);
        sourceField.setPrefWidth(240);

        addBtn.setOnAction(e -> handleAdd());
        updateBtn.setOnAction(e -> handleUpdate());
        removeBtn.setOnAction(e -> handleRemove());

        FlowPane topFields = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_SM,
                firstIngCombo, secondIngCombo, severityCombo, activeCheck);
        FlowPane bottomFields = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_SM,
                descField, sourceField, addBtn, updateBtn, removeBtn);
        formCard.getChildren().addAll(topFields, bottomFields);
    }

    private void handleAdd() {
        ActiveIngredient a = firstIngCombo.getValue();
        ActiveIngredient b = secondIngCombo.getValue();
        if (a == null || b == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("adm.common.selectRowFirst"));
            return;
        }
        try {
            DrugInteraction created = controller.addInteraction(
                    a.getIngredientId(), b.getIngredientId(),
                    severityCombo.getValue(), descField.getText(), sourceField.getText());
            descField.clear();
            refreshRules();
            selectById(created.getInteractionId());
            shell.showNotification(NotificationBar.Level.SUCCESS,
                    context.tr("adm.rules.added") + created.getInteractionId());
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    private void handleUpdate() {
        DrugInteraction sel = rulesTable.getSelectionModel().getSelectedItem();
        if (sel == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("adm.common.selectRowFirst"));
            return;
        }
        try {
            DrugInteraction updated = controller.updateInteraction(
                    sel.getInteractionId(), severityCombo.getValue(),
                    descField.getText(), activeCheck.isSelected(), sourceField.getText());
            refreshRules();
            selectById(updated.getInteractionId());
            shell.showNotification(NotificationBar.Level.SUCCESS,
                    context.tr("adm.rules.updated") + updated.getInteractionId());
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    private void handleRemove() {
        DrugInteraction sel = rulesTable.getSelectionModel().getSelectedItem();
        if (sel == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("adm.common.selectRowFirst"));
            return;
        }
        if (!UiComponents.confirmAction(
                context.tr("adm.common.confirmActionTitle"),
                context.tr("adm.rules.confirmRemove"),
                context.getPalette())) {
            return;
        }
        try {
            controller.removeInteraction(sel.getInteractionId());
            refreshRules();
            shell.showNotification(NotificationBar.Level.SUCCESS, context.tr("adm.rules.removed"));
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    private void selectById(int id) {
        for (DrugInteraction r : rulesTable.getItems()) {
            if (r.getInteractionId() == id) {
                rulesTable.getSelectionModel().select(r);
                populateForm(r);
                return;
            }
        }
    }

    private void populateForm(DrugInteraction sel) {
        if (sel == null) {
            updateBtn.setDisable(true);
            removeBtn.setDisable(true);
            return;
        }
        severityCombo.setValue(sel.getSeverity());
        descField.setText(sel.getDescription());
        sourceField.setText(sel.getRuleSource());
        activeCheck.setSelected(sel.isActive());
        updateBtn.setDisable(false);
        removeBtn.setDisable(false);
    }

    public final void refreshAll() {
        List<ActiveIngredient> ingredients = controller.getAllIngredients();
        firstIngCombo.setItems(FXCollections.observableArrayList(ingredients));
        secondIngCombo.setItems(FXCollections.observableArrayList(ingredients));
        if (!ingredients.isEmpty() && firstIngCombo.getValue() == null) {
            firstIngCombo.setValue(ingredients.get(0));
            secondIngCombo.setValue(ingredients.size() > 1 ? ingredients.get(1) : ingredients.get(0));
        }
        refreshRules();
    }

    private void refreshRules() {
        setupColumns();
        rulesTable.setItems(FXCollections.observableArrayList(controller.searchInteractions(searchField.getText())));
        populateForm(rulesTable.getSelectionModel().getSelectedItem());
        applyThemeAndText();
    }

    @SuppressWarnings("unchecked")
    private void setupColumns() {
        TableColumn<DrugInteraction, Integer> idCol = new TableColumn<>(context.tr("col.id"));
        idCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getInteractionId()));
        idCol.setMinWidth(55);
        idCol.setMaxWidth(75);

        TableColumn<DrugInteraction, String> firstCol = new TableColumn<>(context.tr("adm.rules.firstIng"));
        firstCol.setCellValueFactory(c -> new SimpleStringProperty(
                controller.resolveIngredientName(c.getValue().getFirstIngredientId())));

        TableColumn<DrugInteraction, String> secondCol = new TableColumn<>(context.tr("adm.rules.secondIng"));
        secondCol.setCellValueFactory(c -> new SimpleStringProperty(
                controller.resolveIngredientName(c.getValue().getSecondIngredientId())));

        TableColumn<DrugInteraction, String> sevCol = new TableColumn<>(context.tr("doc.patients.severity"));
        sevCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getSeverity()));

        TableColumn<DrugInteraction, String> activeCol = new TableColumn<>(context.tr("col.active"));
        activeCol.setCellValueFactory(c -> new SimpleStringProperty(
                context.tr(c.getValue().isActive() ? "common.active" : "common.inactive")));

        TableColumn<DrugInteraction, String> srcCol = new TableColumn<>(context.tr("adm.rules.ruleSource"));
        srcCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getRuleSource()));

        TableColumn<DrugInteraction, String> descCol = new TableColumn<>(context.tr("adm.rules.description"));
        descCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getDescription()));

        rulesTable.getColumns().setAll(idCol, firstCol, secondCol, sevCol, activeCol, srcCol, descCol);
    }

    public void applyThemeAndText() {
        ThemePalette palette = context.getPalette();
        bannerContainer.getChildren().setAll(HealthcareCards.sectionBanner(
                context.tr("nav.adm.rules"),
                context.tr("adm.rules.notice"),
                AppIcons.IconType.SHIELD,
                ImageAssetManager.ILL_MEDICAL_RECORDS,
                context.tr("hero.admin.badge"),
                BadgeTone.WARNING,
                palette
        ));
        UiComponents.styleCard(listCard, palette);
        titleLabel.setText(context.tr("adm.rules.title"));
        titleLabel.setGraphic(AppIcons.icon(AppIcons.IconType.SHIELD, 16, palette.getPrimary()));
        titleLabel.setGraphicTextGap(8);
        titleLabel.setFont(UiStyles.FONT_SUBTITLE);
        titleLabel.setTextFill(palette.getTextPrimary());
        noticeLabel.setText(context.tr("adm.rules.notice"));
        noticeLabel.setFont(UiStyles.FONT_SMALL);
        noticeLabel.setTextFill(palette.getTextSecondary());
        searchField.setPromptText(context.tr("adm.rules.searchPrompt"));
        UiComponents.styleTextInput(searchField, palette);
        searchBtn.setText(context.tr("common.search"));
        refreshBtn.setText(context.tr("common.refresh"));
        UiComponents.stylePrimaryButton(searchBtn, palette);
        UiComponents.styleSecondaryButton(refreshBtn, palette);
        setupColumns();
        rulesTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.ILL_MEDICAL_RECORDS, context.tr("adm.rules.title"),
                context.tr("common.noData"), palette));
        UiComponents.configureResponsiveTable(rulesTable, palette);

        UiComponents.styleCard(formCard, palette);
        formCard.setBorder(UiStyles.accentTopBorder(palette.getTeal(), palette.getBorder(), UiStyles.RADIUS_MD));
        firstIngCombo.setPromptText(context.tr("adm.rules.firstIng"));
        secondIngCombo.setPromptText(context.tr("adm.rules.secondIng"));
        UiComponents.styleComboBox(firstIngCombo, palette);
        UiComponents.styleComboBox(secondIngCombo, palette);
        UiComponents.styleComboBox(severityCombo, palette);
        descField.setPromptText(context.tr("adm.rules.description"));
        sourceField.setPromptText(context.tr("adm.rules.ruleSource"));
        UiComponents.styleTextInput(descField, palette);
        UiComponents.styleTextInput(sourceField, palette);
        activeCheck.setText(context.tr("adm.rules.ruleActive"));
        UiComponents.styleCheckBox(activeCheck, palette);
        addBtn.setText(context.tr("adm.rules.addBtn"));
        updateBtn.setText(context.tr("adm.rules.updateBtn"));
        removeBtn.setText(context.tr("adm.rules.removeBtn"));
        UiComponents.styleTealButton(addBtn, palette);
        UiComponents.styleSecondaryButton(updateBtn, palette);
        UiComponents.styleDangerButton(removeBtn, palette);
    }

    public TableView<DrugInteraction> getRulesTableForTest() {
        return rulesTable;
    }

    public CheckBox getActiveCheckForTest() {
        return activeCheck;
    }

    public Button getUpdateBtnForTest() {
        return updateBtn;
    }

    public Button getRemoveBtnForTest() {
        return removeBtn;
    }
}
