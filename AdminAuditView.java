package com.pharmaguide360.gui.views;

import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.gui.components.AppIcons;
import com.pharmaguide360.gui.components.HealthcareCards;
import com.pharmaguide360.gui.components.ImageAssetManager;
import com.pharmaguide360.gui.components.UiComponents;
import com.pharmaguide360.gui.components.UiComponents.BadgeTone;
import com.pharmaguide360.gui.controllers.AdminGovernanceController;
import com.pharmaguide360.gui.theme.ThemePalette;
import com.pharmaguide360.gui.theme.UiStyles;
import com.pharmaguide360.security.AuditEntry;
import java.util.List;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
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
 * Read-only Administrative Audit Trail view displaying append-only audit entries across user,
 * pharmacy, inventory, catalog, rule, order, and backup operations.
 */
public class AdminAuditView extends VBox {
    private final AppContext context;
    private final AdminGovernanceController controller;

    private final VBox bannerContainer = new VBox();
    private final VBox auditCard = new VBox(UiStyles.SPACE_SM);
    private final Label titleLabel = new Label();
    private final Label immutableNoteLabel = new Label();
    private final TextField searchField = new TextField();
    private final DatePicker fromPicker = new DatePicker();
    private final DatePicker toPicker = new DatePicker();
    private final Button searchBtn = new Button();
    private final Button clearBtn = new Button();
    private final Button refreshBtn = new Button();
    private final TableView<AuditEntry> auditTable = new TableView<>();

    public AdminAuditView(AppContext context, AdminGovernanceController controller) {
        this.context = context;
        this.controller = controller;
        setSpacing(UiStyles.SPACE_MD);

        buildAuditCard();
        getChildren().addAll(bannerContainer, auditCard);
        refreshTable();
    }

    private void buildAuditCard() {
        immutableNoteLabel.setWrapText(true);
        searchField.setPrefWidth(260);
        searchField.setOnAction(e -> refreshTable());
        searchBtn.setOnAction(e -> refreshTable());
        clearBtn.setOnAction(e -> {
            searchField.clear();
            fromPicker.setValue(null);
            toPicker.setValue(null);
            refreshTable();
        });
        refreshBtn.setOnAction(e -> refreshTable());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(UiStyles.SPACE_SM, titleLabel, spacer, refreshBtn);
        header.setAlignment(Pos.CENTER_LEFT);

        FlowPane filterRow = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_SM,
                searchField, fromPicker, toPicker, searchBtn, clearBtn);
        auditCard.getChildren().addAll(header, immutableNoteLabel, filterRow, auditTable);
    }

    public final void refreshTable() {
        List<AuditEntry> rows = controller.searchAuditTrail(
                searchField.getText(), fromPicker.getValue(), toPicker.getValue());
        setupColumns();
        auditTable.setItems(FXCollections.observableArrayList(rows));
        applyThemeAndText();
    }

    @SuppressWarnings("unchecked")
    private void setupColumns() {
        TableColumn<AuditEntry, Integer> idCol = new TableColumn<>(context.tr("col.id"));
        idCol.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getAuditId()));
        idCol.setMinWidth(50);
        idCol.setMaxWidth(70);

        TableColumn<AuditEntry, String> timeCol = new TableColumn<>(context.tr("col.date"));
        timeCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getTimestamp() == null ? "" : c.getValue().getTimestamp().withNano(0).toString()));

        TableColumn<AuditEntry, String> actorCol = new TableColumn<>(context.tr("adm.audit.col.actor"));
        actorCol.setCellValueFactory(c -> new SimpleStringProperty(
                "#" + c.getValue().getActorId() + " " + c.getValue().getActorEmail()));

        TableColumn<AuditEntry, String> actionCol = new TableColumn<>(context.tr("adm.audit.col.action"));
        actionCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getAction()));

        TableColumn<AuditEntry, String> entityCol = new TableColumn<>(context.tr("adm.audit.col.entity"));
        entityCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getEntityType() + (c.getValue().getEntityId() > 0
                        ? " #" + c.getValue().getEntityId() : "")));

        TableColumn<AuditEntry, String> outcomeCol = new TableColumn<>(context.tr("adm.audit.col.outcome"));
        outcomeCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().isSuccess() ? "SUCCESS" : "FAILED"));
        outcomeCol.setCellFactory(col -> new TableCell<>() {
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

        TableColumn<AuditEntry, String> detailsCol = new TableColumn<>(context.tr("adm.audit.col.details"));
        detailsCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getDetails()));

        auditTable.getColumns().setAll(idCol, timeCol, actorCol, actionCol, entityCol, outcomeCol, detailsCol);
    }

    public void applyThemeAndText() {
        ThemePalette palette = context.getPalette();
        bannerContainer.getChildren().setAll(HealthcareCards.sectionBanner(
                context.tr("nav.adm.audit"),
                context.tr("adm.audit.immutableNote"),
                AppIcons.IconType.AUDIT,
                ImageAssetManager.ILL_MEDICAL_RECORDS,
                context.tr("hero.admin.badge"),
                BadgeTone.NAVY,
                palette
        ));
        UiComponents.styleCard(auditCard, palette);
        auditCard.setBorder(UiStyles.accentTopBorder(palette.getPrimary(), palette.getBorder(), UiStyles.RADIUS_MD));
        titleLabel.setText(context.tr("adm.audit.title"));
        titleLabel.setGraphic(AppIcons.icon(AppIcons.IconType.AUDIT, 16, palette.getPrimary()));
        titleLabel.setGraphicTextGap(8);
        titleLabel.setFont(UiStyles.FONT_SUBTITLE);
        titleLabel.setTextFill(palette.getTextPrimary());
        immutableNoteLabel.setText(context.tr("adm.audit.immutableNote"));
        immutableNoteLabel.setFont(UiStyles.FONT_SMALL);
        immutableNoteLabel.setTextFill(palette.getTextSecondary());
        searchField.setPromptText(context.tr("adm.audit.searchPrompt"));
        UiComponents.styleTextInput(searchField, palette);
        UiComponents.styleDatePicker(fromPicker, palette);
        UiComponents.styleDatePicker(toPicker, palette);
        searchBtn.setText(context.tr("common.search"));
        clearBtn.setText(context.tr("doc.appt.clearFilters"));
        refreshBtn.setText(context.tr("common.refresh"));
        UiComponents.styleTealButton(searchBtn, palette);
        UiComponents.styleSecondaryButton(clearBtn, palette);
        UiComponents.styleSecondaryButton(refreshBtn, palette);
        setupColumns();
        auditTable.setPlaceholder(HealthcareCards.illustratedEmptyState(
                ImageAssetManager.ILL_MEDICAL_RECORDS, context.tr("adm.audit.title"),
                context.tr("adm.dash.emptyAudit"), palette));
        UiComponents.configureResponsiveTable(auditTable, 4, 10, palette);
    }

    public TextField getSearchFieldForTest() {
        return searchField;
    }

    public TableView<AuditEntry> getAuditTableForTest() {
        return auditTable;
    }
}
