package com.pharmaguide360.medicines;

import com.pharmaguide360.utilities.InputValidator;
import java.io.Serializable;

/**
 * A pharmacologically active substance contained in one or more medicines.
 */
public class ActiveIngredient implements Serializable {
    private static final long serialVersionUID = 1L;

    private final int ingredientId;
    private final String name;
    private final String description;

    public ActiveIngredient(int ingredientId, String name, String description) {
        this.ingredientId = ingredientId;
        this.name = InputValidator.requireNonBlank("Ingredient name", name);
        this.description = description == null ? "" : description.trim();
    }

    public int getIngredientId() {
        return ingredientId;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public String getIngredientInfo() {
        return "Ingredient #" + ingredientId + ": " + name + (description.isEmpty() ? "" : " - " + description);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof ActiveIngredient && ((ActiveIngredient) o).ingredientId == ingredientId;
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(ingredientId);
    }

    @Override
    public String toString() {
        return name;
    }
}
