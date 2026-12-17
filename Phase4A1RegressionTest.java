package com.pharmaguide360;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pharmaguide360.exceptions.UnauthorizedException;
import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.gui.components.UiComponents;
import com.pharmaguide360.gui.controllers.AuthController;
import com.pharmaguide360.gui.controllers.PatientMedicinesController;
import com.pharmaguide360.gui.controllers.PatientMedicinesController.SearchMode;
import com.pharmaguide360.gui.navigation.NavigationManager;
import com.pharmaguide360.gui.navigation.ScreenId;
import com.pharmaguide360.gui.theme.ThemeMode;
import com.pharmaguide360.gui.theme.ThemePalette;
import com.pharmaguide360.gui.views.LoginView;
import com.pharmaguide360.gui.views.MainShellView;
import com.pharmaguide360.gui.views.PatientMedicinesView;
import com.pharmaguide360.intelligence.AlertCategory;
import com.pharmaguide360.medicines.Medicine;
import com.pharmaguide360.storage.SampleData;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.control.TableView;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class Phase4A1RegressionTest {
    @TempDir
    Path tempDir;

    @Test
    void medicineExplorerUiSearchAlternativesAndSingleMedicineSafetyWork() throws Exception {
        Path dataFile = tempDir.resolve("med-ui.dat");
        AppContext ctx = AppContext.initialize(dataFile);
        new AuthController(ctx).login(SampleData.PATIENT_EMAIL, SampleData.PATIENT_PASSWORD);
        NavigationManager nav = new NavigationManager(ctx);

        FxTestHelper.runOnFxThread(() -> {
            MainShellView shell = new MainShellView(ctx, nav);
            PatientMedicinesView view = new PatientMedicinesView(
                    ctx, new PatientMedicinesController(ctx), shell);

            // 1. Search by active ingredient ("Paracetamol" with whitespace and mixed case)
            view.getModeBox().setValue(SearchMode.BY_INGREDIENT);
            view.getSearchField().setText("  pArAcEtAmOl  ");
            view.getSearchButton().fire();
            assertEquals(2, view.getMedicinesTable().getItems().size());
            assertTrue(view.getMedicinesTable().getItems().stream()
                    .anyMatch(m -> m.getName().equals("ParaCare 500")));
            assertTrue(view.getMedicinesTable().getItems().stream()
                    .anyMatch(m -> m.getName().equals("FeverEase Plus")));

            // Partial unrelated string must not match
            view.getSearchField().setText("Para");
            view.getSearchButton().fire();
            assertTrue(view.getMedicinesTable().getItems().isEmpty());

            // 2. Restore all, select ParaCare 500 -> FeverEase Plus appears with shared ingredient
            view.getShowAllButton().fire();
            Medicine paraCare = view.getMedicinesTable().getItems().stream()
                    .filter(m -> m.getName().equals("ParaCare 500")).findFirst().orElseThrow();
            Medicine ibu = view.getMedicinesTable().getItems().stream()
                    .filter(m -> m.getName().equals("IbuRelief 400")).findFirst().orElseThrow();

            view.getMedicinesTable().getSelectionModel().select(paraCare);
            assertTrue(view.getAlternativesList().getItems().stream()
                    .anyMatch(line -> line.contains("FeverEase Plus") && line.contains("Paracetamol")));

            // Switch to IbuRelief 400 and back to ParaCare 500 -> alternatives refresh dynamically
            view.getMedicinesTable().getSelectionModel().select(ibu);
            assertFalse(view.getAlternativesList().getItems().stream()
                    .anyMatch(line -> line.contains("FeverEase Plus")));
            view.getMedicinesTable().getSelectionModel().select(paraCare);
            assertTrue(view.getAlternativesList().getItems().stream()
                    .anyMatch(line -> line.contains("FeverEase Plus") && line.contains("Paracetamol")));

            // 3. Adding the same single medicine twice does not duplicate in basket or trigger DUPLICATE_INGREDIENT
            view.getAddToCheckButton().fire();
            view.getAddToCheckButton().fire();
            assertEquals(1, view.getBasketItems().size());
            view.getAnalyzeButton().fire();
            assertTrue(view.getAlertsTable().getItems().stream()
                    .noneMatch(a -> a.getCategory() == AlertCategory.DUPLICATE_INGREDIENT));

            // 4. Adding FeverEase Plus triggers DUPLICATE_INGREDIENT across two distinct medicines
            Medicine feverPlus = view.getMedicinesTable().getItems().stream()
                    .filter(m -> m.getName().equals("FeverEase Plus")).findFirst().orElseThrow();
            view.getMedicinesTable().getSelectionModel().select(feverPlus);
            view.getAddToCheckButton().fire();
            assertEquals(2, view.getBasketItems().size());
            view.getAnalyzeButton().fire();
            assertEquals(1, view.getAlertsTable().getItems().stream()
                    .filter(a -> a.getCategory() == AlertCategory.DUPLICATE_INGREDIENT).count());
        });
    }

    @Test
    void tableSizingHandlesZeroToManyRowsDeterministically() throws Exception {
        double h0 = UiComponents.calculateTablePrefHeight(0, 2, 8);
        double h1 = UiComponents.calculateTablePrefHeight(1, 2, 8);
        double h2 = UiComponents.calculateTablePrefHeight(2, 2, 8);
        double h5 = UiComponents.calculateTablePrefHeight(5, 2, 8);
        double h10 = UiComponents.calculateTablePrefHeight(10, 2, 8);
        double h50 = UiComponents.calculateTablePrefHeight(50, 2, 8);

        assertEquals(h0, h1);
        assertEquals(h1, h2);
        assertTrue(h5 > h2);
        assertTrue(h10 > h5);
        assertEquals(h10, h50, "large datasets must cap height and scroll internally");

        FxTestHelper.runOnFxThread(() -> {
            TableView<String> table = new TableView<>();
            ObservableList<String> rows = FXCollections.observableArrayList();
            table.setItems(rows);
            UiComponents.configureResponsiveTable(table, ThemePalette.of(ThemeMode.LIGHT));
            assertEquals(h0, table.getPrefHeight());

            rows.add("One");
            assertEquals(h1, table.getPrefHeight());

            rows.add("Two");
            assertEquals(h2, table.getPrefHeight());

            rows.addAll("Three", "Four", "Five");
            assertEquals(h5, table.getPrefHeight());

            List<String> ten = new ArrayList<>();
            for (int i = 1; i <= 10; i++) {
                ten.add("Row " + i);
            }
            rows.setAll(ten);
            assertEquals(h10, table.getPrefHeight());

            List<String> fifty = new ArrayList<>();
            for (int i = 1; i <= 50; i++) {
                fifty.add("Row " + i);
            }
            rows.setAll(fifty);
            assertEquals(h50, table.getPrefHeight());
        });
    }

    @Test
    void loginAndLogoutClearsEmailAndPasswordByDefaultAndGuardsRoutes() throws Exception {
        Path dataFile = tempDir.resolve("login-ux.dat");
        AppContext ctx = AppContext.initialize(dataFile);
        AuthController auth = new AuthController(ctx);
        NavigationManager nav = new NavigationManager(ctx);

        FxTestHelper.runOnFxThread(() -> {
            LoginView loginView = new LoginView(ctx, nav, auth);
            assertFalse(loginView.getRememberEmailCheck().isSelected());

            loginView.getEmailField().setText(SampleData.PATIENT_EMAIL);
            loginView.getPasswordInput().getPasswordField().setText(SampleData.PATIENT_PASSWORD);
            auth.login(loginView.getEmailField().getText(), loginView.getPasswordInput().getText());
            nav.navigateToDashboardForCurrentUser();

            nav.logout();
            assertEquals(ScreenId.LOGIN, nav.getCurrentScreen());
            loginView.resetOnNavigate();
            assertEquals("", loginView.getEmailField().getText());
            assertEquals("", loginView.getPasswordInput().getText());
            assertThrows(UnauthorizedException.class, () -> nav.navigateTo(ScreenId.PATIENT_DASHBOARD));
            assertThrows(UnauthorizedException.class, () -> nav.navigateTo(ScreenId.PATIENT_MEDICINES));

            // Optional Remember Email preserves email only when explicitly checked; password always cleared
            loginView.getRememberEmailCheck().setSelected(true);
            loginView.getEmailField().setText(SampleData.PATIENT_EMAIL);
            loginView.getPasswordInput().getPasswordField().setText(SampleData.PATIENT_PASSWORD);
            loginView.resetOnNavigate();
            assertEquals(SampleData.PATIENT_EMAIL, loginView.getEmailField().getText());
            assertEquals("", loginView.getPasswordInput().getText());
        });
    }
}
