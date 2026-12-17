package com.pharmaguide360.gui.views;

import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.gui.components.AppIcons;
import com.pharmaguide360.gui.components.HealthcareCards;
import com.pharmaguide360.gui.components.ImageAssetManager;
import com.pharmaguide360.gui.components.UiComponents;
import com.pharmaguide360.gui.components.UiComponents.BadgeTone;
import com.pharmaguide360.gui.controllers.PatientMedicalHistoryController;
import com.pharmaguide360.gui.theme.ThemePalette;
import com.pharmaguide360.gui.theme.UiStyles;
import com.pharmaguide360.medical.Allergy;
import com.pharmaguide360.medical.MedicalHistory;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Pure JavaFX Patient Medical History & Allergies screen (read-only view per service security policy).
 */
public class PatientMedicalHistoryView extends VBox {
    private final AppContext context;
    private final PatientMedicalHistoryController controller;

    private final VBox bannerContainer = new VBox();
    private final Label policyNoticeLabel = new Label();
    private final Button refreshBtn = new Button();

    private final VBox allergiesCard = new VBox(UiStyles.SPACE_SM);
    private final Label allergiesTitle = new Label();
    private final TableView<Allergy> allergiesTable = new TableView<>();

    private final VBox diseasesCard = new VBox(UiStyles.SPACE_SM);
    private final Label diseasesTitle = new Label();
    private final ListView<String> diseasesList = new ListView<>();

    private final VBox surgeriesCard = new VBox(UiStyles.SPACE_SM);
    private final Label surgeriesTitle = new Label();
    private final ListView<String> surgeriesList = new ListView<>();

    private final VBox notesCard = new VBox(UiStyles.SPACE_SM);
    private final Label notesTitle = new Label();
    private final ListView<String> notesList = new ListView<>();

    public PatientMedicalHistoryView(AppContext context, PatientMedicalHistoryController controller) {
        this.context = context;
        this.controller = controller;
        setSpacing(UiStyles.SPACE_MD);

        buildHeader();
        allergiesCard.getChildren().addAll(allergiesTitle, allergiesTable);
        diseasesCard.getChildren().addAll(diseasesTitle, diseasesList);
        surgeriesCard.getChildren().addAll(surgeriesTitle, surgeriesList);
        notesCard.getChildren().addAll(notesTitle, notesList);

        getChildren().addAll(allergiesCard, diseasesCard, surgeriesCard, notesCard);
        refreshData();
    }

    private void buildHeader() {
        policyNoticeLabel.setWrapText(true);
        refreshBtn.setOnAction(e -> refreshData());
        getChildren().add(bannerContainer);
    }

    public final void refreshData() {
        MedicalHistory history = controller.getMyMedicalHistory();
        setupAllergyColumns();
        allergiesTable.setItems(FXCollections.observableArrayList(history.getAllergies()));

        diseasesList.setItems(FXCollections.observableArrayList(history.getPreviousDiseases()));
        surgeriesList.setItems(FXCollections.observableArrayList(history.getPreviousSurgeries()));
        notesList.setItems(FXCollections.observableArrayList(history.getMedicalNotes()));

        applyThemeAndText();
    }

    @SuppressWarnings("unchecked")
    private void setupAllergyColumns() {
        TableColumn<Allergy, Integer> idCol = new TableColumn<>(context.tr("col.id"));
        idCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getAllergyId()));
        idCol.setMinWidth(55);
        idCol.setMaxWidth(80);

        TableColumn<Allergy, String> allergenCol = new TableColumn<>(context.tr("history.col.allergen"));
        allergenCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getAllergenName()));

        TableColumn<Allergy, String> reactionCol = new TableColumn<>(context.tr("history.col.reaction"));
        reactionCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getReaction()));

        TableColumn<Allergy, String> severityCol = new TableColumn<>(context.tr("history.col.severity"));
        severityCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getSeverity()));

        allergiesTable.getColumns().setAll(idCol, allergenCol, reactionCol, severityCol);
    }

    public void applyThemeAndText() {
        ThemePalette palette = context.getPalette();
        refreshBtn.setText(context.tr("common.refresh"));
        UiComponents.styleSecondaryButton(refreshBtn, palette);
        bannerContainer.getChildren().setAll(HealthcareCards.sectionBanner(
                context.tr("nav.medicalHistory"),
                context.tr("history.policyNotice"),
                AppIcons.IconType.HISTORY,
                ImageAssetManager.ILL_MEDICAL_RECORDS,
                context.tr("hero.patient.badge"),
                BadgeTone.NAVY,
                palette,
                refreshBtn
        ));

        UiComponents.styleCard(allergiesCard, palette);
        allergiesCard.setBorder(UiStyles.accentTopBorder(palette.getDanger(), palette.getBorder(), UiStyles.RADIUS_MD));
        allergiesTitle.setText(context.tr("history.allergies"));
        allergiesTitle.setGraphic(AppIcons.icon(AppIcons.IconType.SHIELD, 16, palette.getDanger()));
        allergiesTitle.setGraphicTextGap(8);
        allergiesTitle.setFont(UiStyles.FONT_SUBTITLE);
        allergiesTitle.setTextFill(palette.getTextPrimary());
        allergiesTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.ILL_MEDICAL_RECORDS, context.tr("history.allergies"),
                context.tr("history.noAllergies"), palette));
        UiComponents.configureResponsiveTable(allergiesTable, palette);

        UiComponents.styleCard(diseasesCard, palette);
        diseasesTitle.setText(context.tr("history.diseases"));
        diseasesTitle.setGraphic(AppIcons.icon(AppIcons.IconType.HEART_PULSE, 16, palette.getPrimary()));
        diseasesTitle.setGraphicTextGap(8);
        diseasesTitle.setFont(UiStyles.FONT_SUBTITLE);
        diseasesTitle.setTextFill(palette.getTextPrimary());
        diseasesList.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.ILL_PATIENT_CARE, context.tr("history.diseases"),
                context.tr("history.noDiseases"), palette));
        UiComponents.configureResponsiveList(diseasesList, 1, 5, palette);

        UiComponents.styleCard(surgeriesCard, palette);
        surgeriesTitle.setText(context.tr("history.surgeries"));
        surgeriesTitle.setGraphic(AppIcons.icon(AppIcons.IconType.HISTORY, 16, palette.getTeal()));
        surgeriesTitle.setGraphicTextGap(8);
        surgeriesTitle.setFont(UiStyles.FONT_SUBTITLE);
        surgeriesTitle.setTextFill(palette.getTextPrimary());
        surgeriesList.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.ILL_MEDICAL_RECORDS, context.tr("history.surgeries"),
                context.tr("history.noSurgeries"), palette));
        UiComponents.configureResponsiveList(surgeriesList, 1, 5, palette);

        UiComponents.styleCard(notesCard, palette);
        notesTitle.setText(context.tr("history.notes"));
        notesTitle.setGraphic(AppIcons.icon(AppIcons.IconType.PRESCRIPTION, 16, palette.getPrimary()));
        notesTitle.setGraphicTextGap(8);
        notesTitle.setFont(UiStyles.FONT_SUBTITLE);
        notesTitle.setTextFill(palette.getTextPrimary());
        notesList.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.ILL_MEDICAL_RECORDS, context.tr("history.notes"),
                context.tr("history.noNotes"), palette));
        UiComponents.configureResponsiveList(notesList, 1, 5, palette);
    }

    public TableView<Allergy> getAllergiesTable() {
        return allergiesTable;
    }

    public ListView<String> getDiseasesList() {
        return diseasesList;
    }

    public ListView<String> getSurgeriesList() {
        return surgeriesList;
    }

    public ListView<String> getNotesList() {
        return notesList;
    }
}
