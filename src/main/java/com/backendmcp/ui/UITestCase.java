package com.backendmcp.ui;

import java.util.function.Consumer;

public record UITestCase(
    String name,
    String description,
    Consumer<com.microsoft.playwright.Page> action
) {
    public static UITestCase of(String name, String description, Consumer<com.microsoft.playwright.Page> action) {
        return new UITestCase(name, description, action);
    }
}