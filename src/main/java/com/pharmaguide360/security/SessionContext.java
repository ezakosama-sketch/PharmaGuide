package com.pharmaguide360.security;

import com.pharmaguide360.users.User;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Holds the currently authenticated user for an application session.
 */
public class SessionContext {
    private User currentUser;
    private final List<Runnable> clearListeners = new CopyOnWriteArrayList<>();

    public void addOnClearListener(Runnable listener) {
        if (listener != null) {
            clearListeners.add(listener);
        }
    }

    public synchronized Optional<User> getCurrentUserOptional() {
        return Optional.ofNullable(currentUser);
    }

    public synchronized User getCurrentUser() {
        return currentUser;
    }

    public synchronized void setCurrentUser(User user) {
        this.currentUser = user;
    }

    public void clear() {
        synchronized (this) {
            this.currentUser = null;
        }
        for (Runnable listener : clearListeners) {
            listener.run();
        }
    }

    public synchronized boolean isAuthenticated() {
        return currentUser != null && currentUser.isActive();
    }
}
