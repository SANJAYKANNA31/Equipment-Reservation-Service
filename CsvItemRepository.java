package com.internship.equipment.repository;

import com.internship.equipment.domain.EquipmentItem;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class CsvItemRepository implements ItemRepository {
    private static final String HEADER = "item_id,name,total_quantity";
    private final Map<String, EquipmentItem> items = new LinkedHashMap<>();

    public CsvItemRepository(Path seedFile, Path storageFile) {
        try {
            Files.createDirectories(storageFile.toAbsolutePath().getParent());
            if (Files.notExists(storageFile)) {
                if (Files.notExists(seedFile)) {
                    throw new RepositoryException("Inventory seed file does not exist: " + seedFile);
                }
                Files.copy(seedFile, storageFile, StandardCopyOption.COPY_ATTRIBUTES);
            }
            List<String> lines = Files.readAllLines(storageFile, StandardCharsets.UTF_8);
            if (lines.isEmpty() || !HEADER.equals(lines.get(0))) {
                throw new RepositoryException("Invalid item CSV header in " + storageFile);
            }
            for (int i = 1; i < lines.size(); i++) {
                List<String> values = CsvFormat.decode(lines.get(i));
                if (values.size() != 3) {
                    throw new RepositoryException("Invalid item CSV row " + (i + 1) + " in " + storageFile);
                }
                EquipmentItem item = new EquipmentItem(
                        values.get(0), values.get(1), Integer.parseInt(values.get(2)));
                if (items.putIfAbsent(item.id(), item) != null) {
                    throw new RepositoryException("Duplicate item ID in inventory: " + item.id());
                }
            }
        } catch (IOException | NumberFormatException exception) {
            throw new RepositoryException("Unable to load item inventory from " + storageFile, exception);
        }
    }

    @Override
    public Optional<EquipmentItem> findById(String itemId) {
        return Optional.ofNullable(items.get(itemId));
    }

    @Override
    public List<EquipmentItem> findAll() {
        return List.copyOf(items.values());
    }
}
