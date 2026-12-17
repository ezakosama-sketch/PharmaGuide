package com.pharmaguide360.gui.views;

import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.gui.components.AppIcons;
import com.pharmaguide360.gui.components.HealthcareCards;
import com.pharmaguide360.gui.components.ImageAssetManager;
import com.pharmaguide360.gui.components.NotificationBar;
import com.pharmaguide360.gui.components.UiComponents;
import com.pharmaguide360.gui.components.UiComponents.BadgeTone;
import com.pharmaguide360.gui.controllers.PatientMedicinesController;
import com.pharmaguide360.gui.controllers.PatientMedicinesController.PharmacyMedicineOffer;
import com.pharmaguide360.gui.controllers.PatientMedicinesController.SearchMode;
import com.pharmaguide360.gui.theme.ThemePalette;
import com.pharmaguide360.gui.theme.UiStyles;
import com.pharmaguide360.intelligence.SafetyAlert;
import com.pharmaguide360.intelligence.SafetyReport;
import com.pharmaguide360.medicines.ActiveIngredient;
import com.pharmaguide360.medicines.Medicine;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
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
import javafx.scene.layout.VBox;

/**
 * Pure JavaFX Medicine Explorer & Multi-Medicine Safety Checker for Patients.
 * Displays searchable catalog table + medicine cards with active-pharmacy pricing & stock,
 * shared-ingredient alternatives, and rule-based multi-medicine safety analysis.
 */
public class PatientMedicinesView extends VBox {
    private final AppContext context;
    private final PatientMedicinesController controller;
    private final MainShellView shell;

    private final VBox bannerContainer = new VBox();
    private final VBox searchCard = new VBox(UiStyles.SPACE_SM);
    private final Label searchTitle = new Label();
    private final ComboBox<SearchMode> modeBox = new ComboBox<>();
    private final TextField searchField = new TextField();
    private final Button searchBtn = new Button();
    private final Button showAllBtn = new Button();
    private final TableView<Medicine> medicinesTable = new TableView<>();

    private final VBox catalogCardSection = new VBox(UiStyles.SPACE_SM);
    private final Label catalogTitle = new Label();
    private final FlowPane catalogCardsPane = new FlowPane(UiStyles.SPACE_MD, UiStyles.SPACE_MD);

    private final VBox detailsCard = new VBox(UiStyles.SPACE_SM);
    private final Label detailsTitle = new Label();
    private final Label detailsTextLabel = new Label();
    private final Label pharmacyOffersLabel = new Label();
    private final Label alternativesTitle = new Label();
    private final ListView<String> alternativesList = new ListView<>();
    private final Button addToCheckBtn = new Button();

    private final VBox safetyCard = new VBox(UiStyles.SPACE_SM);
    private final Label safetyTitle = new Label();
    private final Label safetyRuleNoticeLabel = new Label();
    private final Label basketLabel = new Label();
    private final ObservableList<Medicine> basketItems = FXCollections.observableArrayList();
    private final ListView<Medicine> basketList = new ListView<>(basketItems);
    private final Button removeBasketBtn = new Button();
    private final Button clearBasketBtn = new Button();
    private final Button analyzeBtn = new Button();
    private final TableView<SafetyAlert> alertsTable = new TableView<>();
    private final Label safetyDisclaimerLabel = new Label();

    private final Map<Integer, String> medicineNameById = new HashMap<>();

    public PatientMedicinesView(AppContext context, PatientMedicinesController controller, MainShellView shell) {
        this.context = context;
        this.controller = controller;
        this.shell = shell;
        setSpacing(UiStyles.SPACE_MD);

        buildSearchCard();
        buildCatalogCardsSection();
        buildDetailsCard();
        buildSafetyCard();

        getChildren().addAll(bannerContainer, searchCard, catalogCardSection, detailsCard, safetyCard);
        loadMedicines(controller.getAllMedicines());
    }

    private void buildSearchCard() {
        modeBox.getItems().setAll(SearchMode.values());
        modeBox.getSelectionModel().select(SearchMode.BY_NAME);
        modeBox.setMinWidth(185);
        modeBox.setPrefWidth(210);
        modeBox.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(SearchMode item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : formatMode(item));
            }
        });
        modeBox.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(SearchMode item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : formatMode(item));
            }
        });

        searchBtn.setOnAction(e -> handleSearch());
        searchField.setOnAction(e -> handleSearch());
        showAllBtn.setOnAction(e -> {
            searchField.clear();
            loadMedicines(controller.getAllMedicines());
        });

        HBox.setHgrow(searchField, Priority.ALWAYS);
        HBox searchBar = new HBox(UiStyles.SPACE_SM, modeBox, searchField, searchBtn, showAllBtn);
        searchBar.setAlignment(Pos.CENTER_LEFT);

        medicinesTable.getSelectionModel().selectedItemProperty().addListener((obs, o, n) -> showMedicineDetails(n));

        searchCard.getChildren().addAll(searchTitle, searchBar, medicinesTable);
    }

    private void buildCatalogCardsSection() {
        catalogCardSection.getChildren().addAll(catalogTitle, catalogCardsPane);
    }

    private void buildDetailsCard() {
        detailsTextLabel.setWrapText(true);
        pharmacyOffersLabel.setWrapText(true);
        addToCheckBtn.setOnAction(e -> handleAddSelectedToBasket());

        detailsCard.getChildren().addAll(
                detailsTitle,
                detailsTextLabel,
                pharmacyOffersLabel,
                alternativesTitle,
                alternativesList,
                addToCheckBtn
        );
    }

    private void buildSafetyCard() {
        safetyRuleNoticeLabel.setWrapText(true);

        removeBasketBtn.setOnAction(e -> {
            Medicine selected = basketList.getSelectionModel().getSelectedItem();
            if (selected != null) {
                basketItems.remove(selected);
            }
        });
        clearBasketBtn.setOnAction(e -> {
            basketItems.clear();
            alertsTable.getItems().clear();
            safetyDisclaimerLabel.setText("");
            UiComponents.updateTableHeight(alertsTable,
                    UiComponents.DEFAULT_MIN_TABLE_ROWS, UiComponents.DEFAULT_MAX_TABLE_ROWS);
        });
        analyzeBtn.setOnAction(e -> handleAnalyzeSafety());

        HBox basketActions = new HBox(UiStyles.SPACE_SM, analyzeBtn, removeBasketBtn, clearBasketBtn);
        basketActions.setAlignment(Pos.CENTER_LEFT);

        safetyDisclaimerLabel.setWrapText(true);

        safetyCard.getChildren().addAll(
                safetyTitle,
                safetyRuleNoticeLabel,
                basketLabel,
                basketList,
                basketActions,
                alertsTable,
                safetyDisclaimerLabel
        );
    }

    private void handleSearch() {
        try {
            List<Medicine> found = controller.searchMedicines(modeBox.getValue(), searchField.getText());
            loadMedicines(found);
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    private void loadMedicines(List<Medicine> list) {
        for (Medicine m : list) {
            medicineNameById.put(m.getMedicineId(), m.getName());
        }
        setupMedicineColumns();
        medicinesTable.setItems(FXCollections.observableArrayList(list));
        rebuildCatalogCards(list);
        if (!list.isEmpty()) {
            medicinesTable.getSelectionModel().selectFirst();
        } else {
            showMedicineDetails(null);
        }
        applyThemeAndText();
    }

    private void rebuildCatalogCards(List<Medicine> list) {
        ThemePalette palette = context.getPalette();
        catalogCardsPane.getChildren().clear();
        if (list.isEmpty()) {
            catalogCardsPane.getChildren().add(HealthcareCards.illustratedEmptyState(
                    ImageAssetManager.MED_ANALGESIC, context.tr("med.catalogTitle"),
                    context.tr("common.noData"), palette));
            return;
        }
        for (Medicine med : list) {
            List<PharmacyMedicineOffer> offers = controller.getActivePharmacyOffers(med.getMedicineId());
            String availabilityText;
            if (offers.isEmpty()) {
                availabilityText = context.tr("med.noActiveOffers");
            } else {
                int totalUnits = offers.stream().mapToInt(PharmacyMedicineOffer::quantity).sum();
                BigDecimal minPrice = offers.stream().map(PharmacyMedicineOffer::price)
                        .min(BigDecimal::compareTo).orElse(BigDecimal.ZERO);
                BigDecimal maxPrice = offers.stream().map(PharmacyMedicineOffer::price)
                        .max(BigDecimal::compareTo).orElse(BigDecimal.ZERO);
                String pricePart = minPrice.compareTo(maxPrice) == 0
                        ? String.format(context.tr("med.priceSingle"), minPrice.doubleValue())
                        : String.format(context.tr("med.priceFrom"), minPrice.doubleValue(), maxPrice.doubleValue());
                availabilityText = String.format(context.tr("med.availableAt"), offers.size(), totalUnits)
                        + "  |  " + pricePart;
            }
            VBox card = HealthcareCards.medicineCard(
                    med,
                    availabilityText,
                    context.getLanguage(),
                    palette,
                    () -> {
                        medicinesTable.getSelectionModel().select(med);
                        medicinesTable.scrollTo(med);
                    });
            card.setOnMouseClicked(e -> {
                medicinesTable.getSelectionModel().select(med);
                medicinesTable.scrollTo(med);
            });
            catalogCardsPane.getChildren().add(card);
        }
    }

    private void showMedicineDetails(Medicine medicine) {
        if (medicine == null) {
            detailsTextLabel.setText(context.tr("med.selectToInspect"));
            pharmacyOffersLabel.setText("");
            alternativesList.getItems().clear();
            return;
        }
        Medicine full = controller.getMedicineDetails(medicine.getMedicineId());
        String nl = System.lineSeparator();
        String ingredients = full.getActiveIngredients().stream()
                .map(ActiveIngredient::getIngredientInfo)
                .collect(Collectors.joining("; "));
        String diseases = full.getRelatedDiseases().isEmpty()
                ? "-"
                : full.getRelatedDiseases().stream().map(Object::toString).collect(Collectors.joining(", "));
        String sideEffects = full.getSideEffects().isEmpty()
                ? "-"
                : String.join("; ", full.getSideEffects());
        String warnings = full.getWarnings().isEmpty()
                ? "-"
                : String.join("; ", full.getWarnings());

        detailsTextLabel.setText(
                "#" + full.getMedicineId() + " — " + full.getName() + nl
                        + context.tr("med.description") + ": " + full.getDescription() + nl
                        + context.tr("med.col.ingredients") + ": " + ingredients + nl
                        + context.tr("med.col.diseases") + ": " + diseases + nl
                        + context.tr("med.dosage") + ": " + full.getDosageInformation() + nl
                        + context.tr("med.sideEffects") + ": " + sideEffects + nl
                        + context.tr("med.warnings") + ": " + warnings
        );

        List<PharmacyMedicineOffer> offers = controller.getActivePharmacyOffers(full.getMedicineId());
        if (offers.isEmpty()) {
            pharmacyOffersLabel.setText(context.tr("med.noActiveOffers"));
        } else {
            String offerLines = offers.stream()
                    .map(o -> o.pharmacyName() + " ($" + o.price() + ", "
                            + context.tr("pharm.col.stock") + ": " + o.quantity() + ")")
                    .collect(Collectors.joining("  |  "));
            pharmacyOffersLabel.setText(context.tr("pharm.pharmaciesTitle") + ": " + offerLines);
        }

        List<Medicine> alts = controller.findAlternatives(full.getMedicineId());
        if (alts.isEmpty()) {
            alternativesList.getItems().clear();
        } else {
            List<String> formatted = new ArrayList<>(alts.size());
            for (Medicine alt : alts) {
                String sharedNames = controller.findSharedIngredients(full.getMedicineId(), alt.getMedicineId())
                        .stream()
                        .map(ActiveIngredient::getName)
                        .collect(Collectors.joining(", "));
                String allNames = alt.getActiveIngredients().stream()
                        .map(ActiveIngredient::getName)
                        .collect(Collectors.joining(", "));
                formatted.add("#" + alt.getMedicineId() + " " + alt.getName()
                        + " | " + context.tr("med.sharedIngredientPrefix") + sharedNames
                        + " | " + context.tr("med.allIngredientsPrefix") + allNames);
            }
            alternativesList.setItems(FXCollections.observableArrayList(formatted));
        }
        UiComponents.configureResponsiveList(alternativesList, 1, 4, context.getPalette());
    }

    private void handleAddSelectedToBasket() {
        Medicine selected = medicinesTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("med.selectPrompt"));
            return;
        }
        boolean alreadyAdded = basketItems.stream()
                .anyMatch(m -> m.getMedicineId() == selected.getMedicineId());
        if (alreadyAdded) {
            shell.showNotification(NotificationBar.Level.INFO, context.tr("med.alreadyInBasket"));
            return;
        }
        basketItems.add(selected);
    }

    private void handleAnalyzeSafety() {
        if (basketItems.isEmpty()) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("med.selectAtLeastOne"));
            return;
        }
        List<Integer> ids = new ArrayList<>();
        for (Medicine m : basketItems) {
            ids.add(m.getMedicineId());
        }
        try {
            SafetyReport report = controller.analyzeSafetyForPatient(ids);
            setupAlertColumns();
            alertsTable.setItems(FXCollections.observableArrayList(report.getAlerts()));
            safetyDisclaimerLabel.setText(report.getDisclaimer());
            UiComponents.configureResponsiveTable(alertsTable, context.getPalette());
            if (!report.hasAlerts()) {
                shell.showNotification(NotificationBar.Level.SUCCESS, context.tr("med.noAlerts"));
            } else if (report.hasHighSeverityAlerts()) {
                shell.showNotification(NotificationBar.Level.ERROR,
                        context.tr("med.sev.HIGH") + " — " + report.getAlerts().size());
            } else {
                shell.showNotification(NotificationBar.Level.WARNING,
                        context.tr("med.sev.MODERATE") + " — " + report.getAlerts().size());
            }
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    private void setupMedicineColumns() {
        TableColumn<Medicine, Integer> idCol = new TableColumn<>(context.tr("col.id"));
        idCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getMedicineId()));
        idCol.setMinWidth(55);
        idCol.setMaxWidth(80);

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
                        .map(Object::toString)
                        .collect(Collectors.joining(", "))));

        medicinesTable.getColumns().setAll(idCol, nameCol, ingCol, disCol);
    }

    @SuppressWarnings("unchecked")
    private void setupAlertColumns() {
        TableColumn<SafetyAlert, String> sevCol = new TableColumn<>(context.tr("med.col.severity"));
        sevCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getSeverity().name()));
        sevCol.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setGraphic(null);
                    setText(null);
                } else {
                    setText(null);
                    setGraphic(UiComponents.statusBadge(
                            context.tr("med.sev." + item),
                            UiComponents.toneForStatus(item),
                            context.getPalette()));
                }
            }
        });

        TableColumn<SafetyAlert, String> catCol = new TableColumn<>(context.tr("med.col.category"));
        catCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCategory().name()));

        TableColumn<SafetyAlert, String> medsCol = new TableColumn<>(context.tr("med.col.affected"));
        medsCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getAffectedMedicineIds().stream()
                        .map(id -> medicineNameById.getOrDefault(id, "#" + id))
                        .collect(Collectors.joining(", "))));

        TableColumn<SafetyAlert, String> ruleCol = new TableColumn<>(context.tr("med.col.rule"));
        ruleCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getRuleSource()));

        TableColumn<SafetyAlert, String> msgCol = new TableColumn<>(context.tr("med.col.message"));
        msgCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getMessage()));

        alertsTable.getColumns().setAll(sevCol, catCol, medsCol, ruleCol, msgCol);
    }

    private String formatMode(SearchMode mode) {
        if (mode == null) {
            return "";
        }
        return switch (mode) {
            case BY_NAME -> context.tr("med.mode.name");
            case BY_INGREDIENT -> context.tr("med.mode.ingredient");
            case BY_DISEASE -> context.tr("med.mode.disease");
        };
    }

    public void applyThemeAndText() {
        ThemePalette palette = context.getPalette();
        bannerContainer.getChildren().setAll(HealthcareCards.sectionBanner(
                context.tr("nav.medicines"),
                context.tr("med.ruleNotice"),
                AppIcons.IconType.MEDICINE,
                ImageAssetManager.MED_ANALGESIC,
                context.tr("hero.patient.badge"),
                BadgeTone.TEAL,
                palette
        ));
        UiComponents.styleCard(searchCard, palette);
        searchTitle.setText(context.tr("med.searchSection"));
        searchTitle.setGraphic(AppIcons.icon(AppIcons.IconType.SEARCH, 16, palette.getPrimary()));
        searchTitle.setGraphicTextGap(8);
        searchTitle.setFont(UiStyles.FONT_SUBTITLE);
        searchTitle.setTextFill(palette.getTextPrimary());

        UiComponents.styleComboBox(modeBox, palette);
        SearchMode selectedMode = modeBox.getValue();
        modeBox.setValue(null);
        modeBox.setValue(selectedMode == null ? SearchMode.BY_NAME : selectedMode);

        searchField.setPromptText(context.tr("med.searchPlaceholder"));
        UiComponents.styleTextInput(searchField, palette);
        searchBtn.setText(context.tr("common.search"));
        showAllBtn.setText(context.tr("common.showAll"));
        UiComponents.stylePrimaryButton(searchBtn, palette);
        UiComponents.styleSecondaryButton(showAllBtn, palette);
        medicinesTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.MED_ANALGESIC, context.tr("med.searchSection"),
                context.tr("common.noData"), palette));
        UiComponents.configureResponsiveTable(medicinesTable, palette);

        UiComponents.styleCard(catalogCardSection, palette);
        catalogTitle.setText(context.tr("med.catalogTitle"));
        catalogTitle.setGraphic(AppIcons.icon(AppIcons.IconType.MEDICINE, 16, palette.getTeal()));
        catalogTitle.setGraphicTextGap(8);
        catalogTitle.setFont(UiStyles.FONT_SUBTITLE);
        catalogTitle.setTextFill(palette.getTextPrimary());
        rebuildCatalogCards(medicinesTable.getItems());

        UiComponents.styleCard(detailsCard, palette);
        detailsTitle.setText(context.tr("med.detailsSection"));
        detailsTitle.setGraphic(AppIcons.icon(AppIcons.IconType.MEDICINE, 16, palette.getPrimary()));
        detailsTitle.setGraphicTextGap(8);
        detailsTitle.setFont(UiStyles.FONT_SUBTITLE);
        detailsTitle.setTextFill(palette.getTextPrimary());
        detailsTextLabel.setFont(UiStyles.FONT_BODY);
        detailsTextLabel.setTextFill(palette.getTextPrimary());
        pharmacyOffersLabel.setFont(UiStyles.FONT_BODY_BOLD);
        pharmacyOffersLabel.setTextFill(palette.getTeal());
        alternativesTitle.setText(context.tr("med.alternativesTitle"));
        alternativesTitle.setFont(UiStyles.FONT_BODY_BOLD);
        alternativesTitle.setTextFill(palette.getTextSecondary());
        alternativesList.setPlaceholder(UiComponents.emptyStatePane(
                AppIcons.IconType.EMPTY, context.tr("med.alternativesTitle"),
                context.tr("common.noData"), palette));
        addToCheckBtn.setText(context.tr("med.addToCheck"));
        UiComponents.styleTealButton(addToCheckBtn, palette);
        showMedicineDetails(medicinesTable.getSelectionModel().getSelectedItem());

        UiComponents.styleCard(safetyCard, palette);
        safetyCard.setBorder(UiStyles.accentTopBorder(palette.getTeal(), palette.getBorder(), UiStyles.RADIUS_MD));
        safetyTitle.setText(context.tr("med.safetySection"));
        safetyTitle.setGraphic(AppIcons.icon(AppIcons.IconType.SHIELD, 16, palette.getTeal()));
        safetyTitle.setGraphicTextGap(8);
        safetyTitle.setFont(UiStyles.FONT_SUBTITLE);
        safetyTitle.setTextFill(palette.getTextPrimary());
        safetyRuleNoticeLabel.setText(context.tr("med.ruleNotice"));
        safetyRuleNoticeLabel.setFont(UiStyles.FONT_SMALL);
        safetyRuleNoticeLabel.setTextFill(palette.getTextSecondary());
        basketLabel.setText(context.tr("med.basketLabel"));
        basketLabel.setFont(UiStyles.FONT_BODY_BOLD);
        basketLabel.setTextFill(palette.getTextPrimary());
        basketList.setPlaceholder(UiComponents.emptyStatePane(
                AppIcons.IconType.MEDICINE, context.tr("med.basketLabel"),
                context.tr("med.selectAtLeastOne"), palette));
        UiComponents.configureResponsiveList(basketList, 1, 4, palette);
        analyzeBtn.setText(context.tr("med.analyzeBtn"));
        removeBasketBtn.setText(context.tr("common.remove"));
        clearBasketBtn.setText(context.tr("common.clear"));
        UiComponents.styleTealButton(analyzeBtn, palette);
        UiComponents.styleSecondaryButton(removeBasketBtn, palette);
        UiComponents.styleSecondaryButton(clearBasketBtn, palette);
        alertsTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.ILL_MEDICAL_RECORDS, context.tr("med.safetySection"),
                context.tr("med.noAlerts"), palette));
        UiComponents.configureResponsiveTable(alertsTable, palette);
        safetyDisclaimerLabel.setFont(UiStyles.FONT_SMALL);
        safetyDisclaimerLabel.setTextFill(palette.getWarning());
    }

    public ComboBox<SearchMode> getModeBox() {
        return modeBox;
    }

    public TextField getSearchField() {
        return searchField;
    }

    public Button getSearchButton() {
        return searchBtn;
    }

    public Button getShowAllButton() {
        return showAllBtn;
    }

    public TableView<Medicine> getMedicinesTable() {
        return medicinesTable;
    }

    public ListView<String> getAlternativesList() {
        return alternativesList;
    }

    public ObservableList<Medicine> getBasketItems() {
        return basketItems;
    }

    public Button getAddToCheckButton() {
        return addToCheckBtn;
    }

    public Button getAnalyzeButton() {
        return analyzeBtn;
    }

    public TableView<SafetyAlert> getAlertsTable() {
        return alertsTable;
    }

    public FlowPane getCatalogCardsPaneForTest() {
        return catalogCardsPane;
    }
}
