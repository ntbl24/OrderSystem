package com.abug.catalog.application.command;

import java.util.UUID;

public record CategoryCommand(String name, String handle, String description, UUID parentId) {}
