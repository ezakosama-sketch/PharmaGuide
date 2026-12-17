package com.pharmaguide360.gui.views;

import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.gui.components.AppIcons;
import com.pharmaguide360.gui.components.HealthcareCards;
import com.pharmaguide360.gui.components.ImageAssetManager;
import com.pharmaguide360.gui.components.NotificationBar;
import com.pharmaguide360.gui.components.UiComponents;
import com.pharmaguide360.gui.components.UiComponents.BadgeTone;
import com.pharmaguide360.gui.controllers.AdminGovernanceController;
import com.pharmaguide360.gui.theme.ThemePalette;
import com.pharmaguide360.gui.theme.UiStyles;
import com.pharmaguide360.services.BackupService.BackupInfo;
import com.pharmaguide360.services.BackupService.SystemHealthReport;
import java.util.List;
import java.util.Map;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Administrator Backup, Recovery, and System Health screen: displays verified runtime/storage
 * diagnostics, creates verified timestamped backups, inspects backup file integrity, and
 * performs confirmed restoration after creating a pre-restore safety backup.
 */
public class AdminBackupHealthView extends VBox {
    private record StatRow(String name, Integer count) {
    }

    private final AppContext context;
    private final AdminGovernanceController controller;
    private final MainShellView shell;

    private final VBox bannerContainer = new VBox();
    private final VBox healthCard = new VBox(UiStyles.SPACE_SM);
    private final Label healthTitle = new Label();
    private final Button refreshBtn = new Button();
    private final Label healthDetailsLabel = new Label();
    private final Label healthWarningLabel = new Label();
    private final TableView<StatRow> countsTable = new TableView<>();

    private final VBox backupCard = new VBox(UiStyles.SPACE_SM);
    private final Label backupTitle = new Label();
    private final Label restoreNoteLabel = new Label();
    private final Button createBackupBtn = new Button();
    private final Button restoreBackupBtn = new Button();
    private final TableView<BackupInfo> backupsTable = new TableView<>();

    public AdminBackupHealthView(AppContext context, AdminGovernanceController controller,
                                 MainShellView shell) {
        this.context = context;
        this.controller = controller;
        this.shell = shell;
        setSpacing(UiStyles.SPACE_MD);

        buildHealthCard();
        buildBackupCard();

        getChildren().addAll(bannerContainer, healthCard, backupCard);
        refreshAll();
    }

    private void buildHealthCard() {
        refreshBtn.setOnAction(e -> refreshAll());
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(UiStyles.SPACE_SM, healthTitle, spacer, refreshBtn);
        header.setAlignment(Pos.CENTER_LEFT);
        healthDetailsLabel.setWrapText(true);
        healthWarningLabel.setWrapText(true);
        healthCard.getChildren().addAll(header, healthDetailsLabel, healthWarningLabel, countsTable);
    }

    private void buildBackupCard() {
        restoreNoteLabel.setWrapText(true);
        createBackupBtn.setOnAction(e -> handleCreateBackup());
        restoreBackupBtn.setOnAction(e -> handleRestoreBackup());
        FlowPane actions = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_SM,
                createBackupBtn, restoreBackupBtn);
        backupCard.getChildren().addAll(backupTitle, restoreNoteLabel, actions, backupsTable);
    }

    private void handleCreateBackup() {
        try {
            BackupInfo info = controller.createBackup();
            refreshAll();
            shell.showNotification(NotificationBar.Level.SUCCESS,
                    context.tr("adm.sys.backupCreated") + info.fileName());
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    private void handleRestoreBackup() {
        BackupInfo selected = backupsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            shell.showNotification(NotificationBar.Level.WARNING, context.tr("adm.common.selectRowFirst"));
            return;
        }
        if (!UiComponents.confirmAction(
                context.tr("adm.common.confirmActionTitle"),
                context.tr("adm.sys.confirmRestore"),
                context.getPalette())) {
            return;
        }
        try {
            controller.restoreBackup(selected.path());
            refreshAll();
            shell.showNotification(NotificationBar.Level.SUCCESS,
                    context.tr("adm.sys.restored") + selected.fileName());
        } catch (RuntimeException ex) {
            shell.showNotification(NotificationBar.Level.ERROR, ex.getMessage());
        }
    }

    public final void refreshAll() {
        SystemHealthReport health = controller.loadSystemHealth();
        healthDetailsLabel.setText(String.format(
                context.tr("adm.sys.summaryFmt"),
                health.appVersion(),
                health.javaVersion(),
                health.osName(),
                health.dataFilePath(),
                context.tr(health.dataFileAvailable() ? "common.yes" : "common.no"),
                context.tr(health.dataFileIntegrityOk() ? "adm.sys.integrityOk" : "adm.sys.integrityBad"),
                health.dataFileSizeBytes(),
                context.tr(health.originalBackupAvailable() ? "common.yes" : "common.no"),
                health.timestampedBackupCount(),
                health.lastSuccessfulBackupAt() == null
                        ? context.tr("adm.sys.noneLabel")
                        : health.lastSuccessfulBackupAt().withNano(0).toString()));
        healthWarningLabel.setText(health.warningMessage());
        healthWarningLabel.setVisible(!health.warningMessage().isEmpty());
        healthWarningLabel.setManaged(!health.warningMessage().isEmpty());

        List<StatRow> statRows = health.recordCounts().entrySet().stream()
                .map(e -> new StatRow(e.getKey(), e.getValue()))
                .toList();
        setupCountColumns();
        countsTable.setItems(FXCollections.observableArrayList(statRows));

        setupBackupColumns();
        backupsTable.setItems(FXCollections.observableArrayList(controller.listBackups()));

        applyThemeAndText();
    }

    @SuppressWarnings("unchecked")
    private void setupCountColumns() {
        TableColumn<StatRow, String> nameCol = new TableColumn<>(context.tr("col.name"));
        nameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().name()));

        TableColumn<StatRow, Integer> countCol = new TableColumn<>(context.tr("col.total"));
        countCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().count()));

        countsTable.getColumns().setAll(nameCol, countCol);
    }

    @SuppressWarnings("unchecked")
    private void setupBackupColumns() {
        TableColumn<BackupInfo, String> fileCol = new TableColumn<>(context.tr("col.name"));
        fileCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().fileName()));

        TableColumn<BackupInfo, Long> sizeCol = new TableColumn<>(context.tr("col.quantity"));
        sizeCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().sizeBytes()));

        TableColumn<BackupInfo, String> modCol = new TableColumn<>(context.tr("col.date"));
        modCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().modifiedAt() == null ? "" : c.getValue().modifiedAt().withNano(0).toString()));

        TableColumn<BackupInfo, String> intCol = new TableColumn<>(context.tr("col.status"));
        intCol.setCellValueFactory(c -> new SimpleStringProperty(
                context.tr(c.getValue().validIntegrity() ? "adm.sys.integrityOk" : "adm.sys.integrityBad")));

        TableColumn<BackupInfo, String> msgCol = new TableColumn<>(context.tr("col.notes"));
        msgCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().statusMessage()));

        backupsTable.getColumns().setAll(fileCol, sizeCol, modCol, intCol, msgCol);
    }

    public void applyThemeAndText() {
        ThemePalette palette = context.getPalette();
        bannerContainer.getChildren().setAll(HealthcareCards.sectionBanner(
                context.tr("nav.adm.system"),
                context.tr("adm.sys.restoreNote"),
                AppIcons.IconType.BACKUP,
                ImageAssetManager.HOSP_MEDICAL_CENTER,
                context.tr("hero.admin.badge"),
                BadgeTone.TEAL,
                palette
        ));
        UiComponents.styleCard(healthCard, palette);
        healthCard.setBorder(UiStyles.accentTopBorder(palette.getPrimary(), palette.getBorder(), UiStyles.RADIUS_MD));
        healthTitle.setText(context.tr("adm.sys.healthTitle"));
        healthTitle.setGraphic(AppIcons.icon(AppIcons.IconType.HEART_PULSE, 16, palette.getTeal()));
        healthTitle.setGraphicTextGap(8);
        healthTitle.setFont(UiStyles.FONT_SUBTITLE);
        healthTitle.setTextFill(palette.getTextPrimary());
        refreshBtn.setText(context.tr("common.refresh"));
        UiComponents.styleSecondaryButton(refreshBtn, palette);
        healthDetailsLabel.setFont(UiStyles.FONT_BODY);
        healthDetailsLabel.setTextFill(palette.getTextSecondary());
        healthWarningLabel.setFont(UiStyles.FONT_BODY_BOLD);
        healthWarningLabel.setTextFill(palette.getWarning());
        setupCountColumns();
        countsTable.setPlaceholder(UiComponents.emptyStatePane(
                AppIcons.IconType.CHART, context.tr("adm.sys.healthTitle"),
                context.tr("common.noData"), palette));
        UiComponents.configureResponsiveTable(countsTable, 3, 9, palette);

        UiComponents.styleCard(backupCard, palette);
        backupCard.setBorder(UiStyles.accentTopBorder(palette.getTeal(), palette.getBorder(), UiStyles.RADIUS_MD));
        backupTitle.setText(context.tr("adm.sys.backupTitle"));
        backupTitle.setGraphic(AppIcons.icon(AppIcons.IconType.BACKUP, 16, palette.getPrimary()));
        backupTitle.setGraphicTextGap(8);
        backupTitle.setFont(UiStyles.FONT_SUBTITLE);
        backupTitle.setTextFill(palette.getTextPrimary());
        restoreNoteLabel.setText(context.tr("adm.sys.restoreNote"));
        restoreNoteLabel.setFont(UiStyles.FONT_SMALL);
        restoreNoteLabel.setTextFill(palette.getTextSecondary());
        createBackupBtn.setText(context.tr("adm.sys.createBackupBtn"));
        restoreBackupBtn.setText(context.tr("adm.sys.restoreBtn"));
        UiComponents.styleTealButton(createBackupBtn, palette);
        UiComponents.styleDangerButton(restoreBackupBtn, palette);
        setupBackupColumns();
        backupsTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.HOSP_RECEPTION, context.tr("adm.sys.backupTitle"),
                context.tr("common.noData"), palette));
        UiComponents.configureResponsiveTable(backupsTable, palette);
    }

    public TableView<BackupInfo> getBackupsTableForTest() {
        return backupsTable;
    }

    public Button getCreateBackupBtnForTest() {
        return createBackupBtn;
    }

    public Button getRestoreBackupBtnForTest() {
        return restoreBackupBtn;
    }
}
