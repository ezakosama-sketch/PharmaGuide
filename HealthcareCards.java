package com.pharmaguide360.gui.components;

import com.pharmaguide360.appointments.DoctorSchedule;
import com.pharmaguide360.gui.components.AppIcons.IconType;
import com.pharmaguide360.gui.components.UiComponents.BadgeTone;
import com.pharmaguide360.gui.theme.I18n;
import com.pharmaguide360.gui.theme.Language;
import com.pharmaguide360.gui.theme.ThemePalette;
import com.pharmaguide360.gui.theme.UiStyles;
import com.pharmaguide360.medicines.ActiveIngredient;
import com.pharmaguide360.medicines.Medicine;
import com.pharmaguide360.pharmacy.Pharmacy;
import com.pharmaguide360.users.Doctor;
import com.pharmaguide360.users.Patient;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;

/**
 * Reusable pure-JavaFX healthcare cards, illustrated banners, entity profiles,
 * and illustrated empty states backed exclusively by offline {@link ImageAssetManager} visuals
 * and real backend domain models (no fabricated ratings, reviews, or clinical claims).
 */
public final class HealthcareCards {
    private HealthcareCards() {
    }

    /** Creates a rounded-corner clipped ImageView wrapper loaded asynchronously via ImageAssetManager. */
    public static StackPane framedImage(String assetKey, double width, double height,
                                        double cornerRadius, ThemePalette palette) {
        ImageView view = new ImageView();
        view.setFitWidth(width);
        view.setFitHeight(height);
        view.setPreserveRatio(true);
        view.setSmooth(true);

        Rectangle clip = new Rectangle(width, height);
        clip.setArcWidth(cornerRadius * 2);
        clip.setArcHeight(cornerRadius * 2);

        StackPane frame = new StackPane(view);
        frame.setMinSize(width, height);
        frame.setPrefSize(width, height);
        frame.setMaxSize(width, height);
        frame.setClip(clip);
        frame.setBackground(UiStyles.solidBg(palette.getTealBg(), cornerRadius));
        frame.setBorder(UiStyles.strokeBorder(palette.getBorder(), cornerRadius, 1));

        ImageAssetManager.getDefault().loadInto(view, assetKey, width, height, palette);
        return frame;
    }

    /** Full-width dashboard hero section pairing navy header, role badge, actions, and visual artwork. */
    public static VBox heroBanner(String title, String subtitle, String badgeText,
                                  String assetKey, List<Node> actionControls, ThemePalette palette) {
        VBox hero = new VBox(UiStyles.SPACE_SM);
        UiComponents.styleHeroCard(hero, palette);

        HBox layout = new HBox(UiStyles.SPACE_LG);
        layout.setAlignment(Pos.CENTER_LEFT);

        VBox textColumn = new VBox(UiStyles.SPACE_XS);
        HBox.setHgrow(textColumn, Priority.ALWAYS);

        if (badgeText != null && !badgeText.isBlank()) {
            Label badge = new Label(badgeText);
            badge.setFont(UiStyles.FONT_BADGE);
            badge.setTextFill(palette.getTealBg());
            badge.setPadding(new Insets(3, 10, 3, 10));
            badge.setBackground(UiStyles.solidBg(palette.getTeal(), UiStyles.RADIUS_PILL));
            textColumn.getChildren().add(badge);
        }

        Label titleLbl = new Label(title);
        titleLbl.setFont(UiStyles.FONT_HERO);
        titleLbl.setTextFill(Color.WHITE);
        titleLbl.setWrapText(true);

        Label subtitleLbl = new Label(subtitle);
        subtitleLbl.setFont(UiStyles.FONT_BODY);
        subtitleLbl.setTextFill(Color.rgb(226, 232, 240));
        subtitleLbl.setWrapText(true);

        textColumn.getChildren().addAll(titleLbl, subtitleLbl);
        if (actionControls != null && !actionControls.isEmpty()) {
            FlowPane actions = new FlowPane(UiStyles.SPACE_SM, UiStyles.SPACE_XS);
            actions.setAlignment(Pos.CENTER_LEFT);
            actions.setPadding(new Insets(4, 0, 0, 0));
            actions.getChildren().addAll(actionControls);
            textColumn.getChildren().add(actions);
        }

        StackPane artwork = framedImage(assetKey, 160, 90, UiStyles.RADIUS_SM, palette);
        artwork.setBorder(UiStyles.strokeBorder(palette.getTeal(), UiStyles.RADIUS_SM, 1.4));
        layout.getChildren().addAll(textColumn, artwork);
        hero.getChildren().add(layout);
        return hero;
    }

    /** Compact screen-top illustrated banner integrating visual context across workspace screens. */
    public static VBox sectionBanner(String title, String subtitle, IconType iconType,
                                     String assetKey, String badgeText, BadgeTone badgeTone,
                                     ThemePalette palette, Node... trailingActions) {
        VBox banner = UiComponents.card(palette);
        banner.setBorder(UiStyles.accentTopBorder(palette.getTeal(), palette.getBorder(), UiStyles.RADIUS_MD));

        HBox row = new HBox(UiStyles.SPACE_MD);
        row.setAlignment(Pos.CENTER_LEFT);

        StackPane thumb = framedImage(assetKey, 104, 59, UiStyles.RADIUS_SM, palette);

        VBox textCol = new VBox(4);
        textCol.setMinWidth(0);
        HBox.setHgrow(textCol, Priority.ALWAYS);
        HBox titleRow = new HBox(UiStyles.SPACE_XS);
        titleRow.setAlignment(Pos.CENTER_LEFT);
        if (iconType != null) {
            titleRow.getChildren().add(AppIcons.icon(iconType, 18, palette.getTeal()));
        }
        Label titleLbl = new Label(title);
        titleLbl.setFont(UiStyles.FONT_TITLE);
        titleLbl.setTextFill(palette.getTextPrimary());
        titleLbl.setWrapText(true);
        titleRow.getChildren().add(titleLbl);
        if (badgeText != null && !badgeText.isBlank()) {
            titleRow.getChildren().add(UiComponents.statusBadge(badgeText,
                    badgeTone != null ? badgeTone : BadgeTone.TEAL, palette));
        }

        Label subLbl = new Label(subtitle);
        subLbl.setFont(UiStyles.FONT_SMALL);
        subLbl.setTextFill(palette.getTextSecondary());
        subLbl.setWrapText(true);
        textCol.getChildren().addAll(titleRow, subLbl);

        row.getChildren().addAll(thumb, textCol);
        if (trailingActions != null && trailingActions.length > 0) {
            HBox actions = new HBox(UiStyles.SPACE_XS);
            actions.setAlignment(Pos.CENTER_RIGHT);
            actions.setMinWidth(Region.USE_PREF_SIZE);
            HBox.setHgrow(actions, Priority.NEVER);
            for (Node act : trailingActions) {
                if (act instanceof Region r) {
                    r.setMinWidth(Region.USE_PREF_SIZE);
                }
                actions.getChildren().add(act);
            }
            row.getChildren().add(actions);
        }
        banner.getChildren().add(row);
        return banner;
    }

    /** Doctor card with portrait, specialty, experience, fee, schedule hours, and optional click action. */
    public static VBox doctorCard(Doctor doctor, Language lang, ThemePalette palette, Runnable onSelect) {
        VBox card = new VBox(UiStyles.SPACE_SM);
        card.setPadding(new Insets(14));
        card.setMinWidth(260);
        card.setPrefWidth(310);
        card.setMaxWidth(380);
        card.setBackground(UiStyles.solidBg(palette.getSurfaceBg(), UiStyles.RADIUS_MD));
        card.setBorder(UiStyles.strokeBorder(palette.getBorder(), UiStyles.RADIUS_MD, 1));
        card.setEffect(UiStyles.cardShadow(palette));

        HBox topRow = new HBox(UiStyles.SPACE_SM);
        topRow.setAlignment(Pos.CENTER_LEFT);
        StackPane portrait = framedImage(ImageAssetManager.resolveDoctorAsset(doctor), 68, 68, 34, palette);

        VBox identity = new VBox(4);
        HBox.setHgrow(identity, Priority.ALWAYS);
        Label nameLbl = new Label(doctor.getName());
        nameLbl.setFont(UiStyles.FONT_SUBTITLE);
        nameLbl.setTextFill(palette.getTextPrimary());
        nameLbl.setWrapText(true);

        HBox badges = new HBox(6);
        badges.setAlignment(Pos.CENTER_LEFT);
        badges.getChildren().addAll(
                UiComponents.statusBadge(doctor.getSpecialization(), BadgeTone.TEAL, palette),
                UiComponents.statusBadge(
                        I18n.get(lang, doctor.isActive() ? "common.active" : "common.inactive"),
                        doctor.isActive() ? BadgeTone.SUCCESS : BadgeTone.DANGER, palette)
        );
        identity.getChildren().addAll(nameLbl, badges);
        topRow.getChildren().addAll(portrait, identity);

        Label expLbl = UiComponents.mutedLabel(String.format(
                I18n.get(lang, "card.doctor.experience"),
                doctor.getExperienceYears(), I18n.get(lang, "common.years")), palette);
        Label feeLbl = UiComponents.fieldLabel(String.format(
                I18n.get(lang, "card.doctor.fee"), doctor.getConsultationFee()), palette);

        HBox metaRow = new HBox(UiStyles.SPACE_SM, expLbl);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        metaRow.getChildren().addAll(spacer, feeLbl);

        DoctorSchedule schedule = doctor.getSchedule();
        String schedText = schedule != null && !schedule.getWorkingDays().isEmpty()
                ? String.format(I18n.get(lang, "card.doctor.schedule"),
                schedule.getStartTime(), schedule.getEndTime(), schedule.getWorkingDays().size())
                : I18n.get(lang, "card.doctor.noSchedule");
        Label schedLbl = UiComponents.mutedLabel(schedText, palette);

        card.getChildren().addAll(topRow, metaRow, schedLbl);
        if (onSelect != null) {
            Button selectBtn = UiComponents.secondaryButton(I18n.get(lang, "card.doctor.selectAction"), palette);
            selectBtn.setMaxWidth(Double.MAX_VALUE);
            selectBtn.setOnAction(e -> onSelect.run());
            card.getChildren().add(selectBtn);
        }
        return card;
    }

    /** Pharmacy card showing storefront image, active status badge, address, phone, and inventory count. */
    public static VBox pharmacyCard(Pharmacy pharmacy, Language lang, ThemePalette palette, Runnable onSelect) {
        VBox card = new VBox(UiStyles.SPACE_SM);
        card.setPadding(new Insets(14));
        card.setMinWidth(260);
        card.setPrefWidth(310);
        card.setMaxWidth(380);
        card.setBackground(UiStyles.solidBg(palette.getSurfaceBg(), UiStyles.RADIUS_MD));
        card.setBorder(UiStyles.strokeBorder(palette.getBorder(), UiStyles.RADIUS_MD, 1));
        card.setEffect(UiStyles.cardShadow(palette));

        HBox header = new HBox(UiStyles.SPACE_SM);
        header.setAlignment(Pos.CENTER_LEFT);
        String asset = ImageAssetManager.resolvePharmacyAsset(
                pharmacy.getPharmacyId(), pharmacy.getName(), pharmacy.isActive());
        StackPane thumb = framedImage(asset, 92, 60, UiStyles.RADIUS_SM, palette);

        VBox info = new VBox(4);
        HBox.setHgrow(info, Priority.ALWAYS);
        Label nameLbl = new Label(pharmacy.getName());
        nameLbl.setFont(UiStyles.FONT_SUBTITLE);
        nameLbl.setTextFill(palette.getTextPrimary());
        nameLbl.setWrapText(true);

        HBox statusRow = new HBox(6);
        statusRow.setAlignment(Pos.CENTER_LEFT);
        statusRow.getChildren().addAll(
                UiComponents.statusBadge(
                        I18n.get(lang, pharmacy.isActive() ? "common.active" : "common.inactive"),
                        pharmacy.isActive() ? BadgeTone.SUCCESS : BadgeTone.DANGER, palette),
                UiComponents.statusBadge(
                        String.format(I18n.get(lang, "card.pharmacy.items"), pharmacy.getInventory().size()),
                        BadgeTone.NAVY, palette)
        );
        info.getChildren().addAll(nameLbl, statusRow);
        header.getChildren().addAll(thumb, info);

        Label addressLbl = UiComponents.mutedLabel(pharmacy.getAddress(), palette);
        Label phoneLbl = UiComponents.mutedLabel(
                String.format(I18n.get(lang, "card.pharmacy.phone"), pharmacy.getPhone()), palette);

        card.getChildren().addAll(header, addressLbl, phoneLbl);
        if (onSelect != null && pharmacy.isActive()) {
            Button selectBtn = UiComponents.secondaryButton(I18n.get(lang, "card.pharmacy.selectAction"), palette);
            selectBtn.setMaxWidth(Double.MAX_VALUE);
            selectBtn.setOnAction(e -> onSelect.run());
            card.getChildren().add(selectBtn);
        }
        return card;
    }

    /** Medicine card featuring category packaging image, active ingredient chips, dosage, and warnings. */
    public static VBox medicineCard(Medicine medicine, String availabilityText,
                                    Language lang, ThemePalette palette, Runnable onSelect) {
        VBox card = new VBox(UiStyles.SPACE_SM);
        card.setPadding(new Insets(14));
        card.setMinWidth(270);
        card.setPrefWidth(320);
        card.setMaxWidth(420);
        card.setBackground(UiStyles.solidBg(palette.getSurfaceBg(), UiStyles.RADIUS_MD));
        card.setBorder(UiStyles.strokeBorder(palette.getBorder(), UiStyles.RADIUS_MD, 1));
        card.setEffect(UiStyles.cardShadow(palette));

        HBox header = new HBox(UiStyles.SPACE_SM);
        header.setAlignment(Pos.CENTER_LEFT);
        StackPane thumb = framedImage(ImageAssetManager.resolveMedicineAsset(medicine), 68, 68, UiStyles.RADIUS_SM, palette);

        VBox titleCol = new VBox(4);
        HBox.setHgrow(titleCol, Priority.ALWAYS);
        Label nameLbl = new Label(medicine.getName());
        nameLbl.setFont(UiStyles.FONT_SUBTITLE);
        nameLbl.setTextFill(palette.getPrimary());
        nameLbl.setWrapText(true);
        titleCol.getChildren().add(nameLbl);

        if (availabilityText != null && !availabilityText.isBlank()) {
            titleCol.getChildren().add(UiComponents.statusBadge(availabilityText, BadgeTone.TEAL, palette));
        }
        header.getChildren().addAll(thumb, titleCol);

        FlowPane chips = new FlowPane(6, 6);
        for (ActiveIngredient ing : medicine.getActiveIngredients()) {
            chips.getChildren().add(UiComponents.statusBadge(ing.getName(), BadgeTone.NAVY, palette));
        }

        Label descLbl = new Label(medicine.getDescription());
        descLbl.setFont(UiStyles.FONT_BODY);
        descLbl.setTextFill(palette.getTextPrimary());
        descLbl.setWrapText(true);

        Label dosageLbl = UiComponents.mutedLabel(String.format(
                I18n.get(lang, "card.medicine.dosage"), medicine.getDosageInformation()), palette);

        card.getChildren().addAll(header, chips, descLbl, dosageLbl);
        if (!medicine.getWarnings().isEmpty()) {
            Label warnLbl = new Label(String.join(" | ", medicine.getWarnings()));
            warnLbl.setFont(UiStyles.FONT_SMALL);
            warnLbl.setTextFill(palette.getWarning());
            warnLbl.setWrapText(true);
            card.getChildren().add(warnLbl);
        }
        if (onSelect != null) {
            Button btn = UiComponents.secondaryButton(I18n.get(lang, "card.medicine.selectAction"), palette);
            btn.setMaxWidth(Double.MAX_VALUE);
            btn.setOnAction(e -> onSelect.run());
            card.getChildren().add(btn);
        }
        return card;
    }

    /** Clinical facility overview card grounded strictly in real active Doctor specializations & counts. */
    public static VBox hospitalNetworkCard(List<Doctor> doctors, String titleOverride,
                                             String specializationHint, Language lang, ThemePalette palette) {
        VBox card = UiComponents.card(palette);
        HBox row = new HBox(UiStyles.SPACE_MD);
        row.setAlignment(Pos.CENTER_LEFT);

        String asset = ImageAssetManager.resolveHospitalAsset(specializationHint);
        StackPane banner = framedImage(asset, 144, 81, UiStyles.RADIUS_SM, palette);

        VBox col = new VBox(6);
        HBox.setHgrow(col, Priority.ALWAYS);

        List<Doctor> activeDocs = doctors == null ? List.of() : doctors.stream().filter(Doctor::isActive).toList();
        Set<String> specs = new LinkedHashSet<>();
        for (Doctor d : activeDocs) {
            if (d.getSpecialization() != null && !d.getSpecialization().isBlank()) {
                specs.add(d.getSpecialization());
            }
        }

        HBox topRow = new HBox(8);
        topRow.setAlignment(Pos.CENTER_LEFT);
        Label titleLbl = UiComponents.sectionTitle(
                titleOverride != null ? titleOverride : I18n.get(lang, "card.hospital.networkTitle"), palette);
        Label countBadge = UiComponents.statusBadge(
                String.format(I18n.get(lang, "card.hospital.activeDoctors"), activeDocs.size()),
                activeDocs.isEmpty() ? BadgeTone.WARNING : BadgeTone.SUCCESS, palette);
        topRow.getChildren().addAll(titleLbl, countBadge);

        Label subLbl = UiComponents.mutedLabel(I18n.get(lang, "card.hospital.networkSubtitle"), palette);
        col.getChildren().addAll(topRow, subLbl);

        if (specs.isEmpty()) {
            col.getChildren().add(UiComponents.mutedLabel(I18n.get(lang, "card.hospital.noDoctors"), palette));
        } else {
            FlowPane specChips = new FlowPane(6, 6);
            for (String spec : specs) {
                specChips.getChildren().add(UiComponents.statusBadge(spec, BadgeTone.TEAL, palette));
            }
            col.getChildren().add(specChips);
        }

        row.getChildren().addAll(banner, col);
        card.getChildren().add(row);
        return card;
    }

    /** Patient identity card displaying stored profile fields with offline care artwork. */
    public static VBox patientProfileCard(Patient patient, Language lang, ThemePalette palette) {
        VBox card = UiComponents.card(palette);
        card.setBorder(UiStyles.accentTopBorder(palette.getPrimary(), palette.getBorder(), UiStyles.RADIUS_MD));

        HBox row = new HBox(UiStyles.SPACE_MD);
        row.setAlignment(Pos.CENTER_LEFT);
        StackPane thumb = framedImage(ImageAssetManager.ILL_PATIENT_CARE, 96, 54, UiStyles.RADIUS_SM, palette);

        VBox details = new VBox(4);
        HBox.setHgrow(details, Priority.ALWAYS);

        HBox topRow = new HBox(8);
        topRow.setAlignment(Pos.CENTER_LEFT);
        Label nameLbl = new Label(patient.getName());
        nameLbl.setFont(UiStyles.FONT_SUBTITLE);
        nameLbl.setTextFill(palette.getTextPrimary());
        topRow.getChildren().addAll(
                nameLbl,
                UiComponents.statusBadge(String.format(I18n.get(lang, "card.patient.id"), patient.getId()),
                        BadgeTone.NAVY, palette),
                UiComponents.statusBadge(
                        I18n.get(lang, patient.isActive() ? "common.active" : "common.inactive"),
                        patient.isActive() ? BadgeTone.SUCCESS : BadgeTone.DANGER, palette)
        );

        Label contactLbl = UiComponents.mutedLabel(
                patient.getEmail() + "  |  " + patient.getPhone() + "  |  " + patient.getAddress(), palette);
        Label bioLbl = UiComponents.mutedLabel(
                String.format(I18n.get(lang, "card.patient.dob"), patient.getDateOfBirth())
                        + "  |  "
                        + String.format(I18n.get(lang, "card.patient.gender"), patient.getGender()),
                palette);

        details.getChildren().addAll(topRow, contactLbl, bioLbl);
        row.getChildren().addAll(thumb, details);
        card.getChildren().add(row);
        return card;
    }

    /** Illustrated empty state pairing an offline illustration PNG with heading and helper subtitle. */
    public static VBox illustratedEmptyState(String assetKey, String title, String subtitle, ThemePalette palette) {
        VBox box = new VBox(UiStyles.SPACE_SM);
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(18));
        box.setBackground(UiStyles.solidBg(palette.getAppBg(), UiStyles.RADIUS_MD));
        box.setBorder(UiStyles.strokeBorder(palette.getBorder(), UiStyles.RADIUS_MD, 1));

        StackPane artwork = framedImage(assetKey, 136, 77, UiStyles.RADIUS_SM, palette);
        Label titleLbl = new Label(title);
        titleLbl.setFont(UiStyles.FONT_BODY_BOLD);
        titleLbl.setTextFill(palette.getTextPrimary());
        titleLbl.setWrapText(true);

        box.getChildren().addAll(artwork, titleLbl);
        if (subtitle != null && !subtitle.isBlank()) {
            Label subLbl = UiComponents.mutedLabel(subtitle, palette);
            subLbl.setAlignment(Pos.CENTER);
            box.getChildren().add(subLbl);
        }
        return box;
    }
}
