package com.pharmaguide360.gui.navigation;

import com.pharmaguide360.exceptions.UnauthorizedException;
import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.users.User;
import java.util.function.Consumer;

/**
 * Central role-aware screen navigator. Enforces authentication and role checks
 * before switching to any restricted screen.
 */
public class NavigationManager {
    private final AppContext context;
    private ScreenId currentScreen = ScreenId.LOGIN;
    private Consumer<ScreenId> onNavigate;

    public NavigationManager(AppContext context) {
        this.context = context;
    }

    public void setOnNavigate(Consumer<ScreenId> onNavigate) {
        this.onNavigate = onNavigate;
    }

    public ScreenId getCurrentScreen() {
        return currentScreen;
    }

    public void navigateTo(ScreenId target) {
        if (target == null) {
            throw new IllegalArgumentException("Target screen is required.");
        }
        User currentUser = context.getSessionContext().getCurrentUser();
        if (!target.isAllowedFor(currentUser)) {
            throw new UnauthorizedException("Access denied: you are not authorized to open " + target + ".");
        }
        this.currentScreen = target;
        if (onNavigate != null) {
            onNavigate.accept(target);
        }
    }

    public void navigateToDashboardForCurrentUser() {
        User currentUser = context.getSessionContext().getCurrentUser();
        if (currentUser == null || !currentUser.isActive()) {
            throw new UnauthorizedException("Authentication is required.");
        }
        navigateTo(ScreenId.dashboardForRole(currentUser.getRole()));
    }

    public void refreshCurrentScreen() {
        navigateTo(currentScreen);
    }

    public void logout() {
        context.getUserService().logout();
        context.saveQuietly();
        navigateTo(ScreenId.LOGIN);
    }
}
