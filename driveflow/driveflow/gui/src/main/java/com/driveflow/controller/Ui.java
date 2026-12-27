package com.driveflow.controller;

import java.io.IOException;
import java.time.*;
import java.util.*;
import javafx.beans.property.SimpleObjectProperty;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.stage.Stage;

/** Small helpers shared by the controllers. */
final class Ui {

    record Item(int id, String label) {
        @Override public String toString() { return label; }
    }

    interface Action {
        void run() throws Exception;
    }

    /** Runs the action and shows any error (including trigger messages) in a dialog. */
    static void run(Action action) {
        try {
            action.run();
        } catch (Exception e) {
            new Alert(Alert.AlertType.ERROR, e.getMessage()).showAndWait();
        }
    }

    static void info(String message) {
        new Alert(Alert.AlertType.INFORMATION, message).showAndWait();
    }

    /** Opens a screen in a new window and returns its controller. */
    static <T> T open(String path) throws IOException {
        FXMLLoader loader = new FXMLLoader(Ui.class.getResource("/fxml/" + path + ".fxml"));
        Stage stage = new Stage();
        stage.setScene(new Scene(loader.load()));
        stage.show();
        return loader.getController();
    }

    /** Fills a table, with one column per database column. */
    static void show(TableView<Map<String, Object>> table, List<Map<String, Object>> rows) {
        table.getColumns().clear();
        if (!rows.isEmpty()) {
            for (String key : rows.get(0).keySet()) {
                TableColumn<Map<String, Object>, Object> column = new TableColumn<>(key.replace('_', ' '));
                column.setCellValueFactory(cell -> new SimpleObjectProperty<>(cell.getValue().get(key)));
                table.getColumns().add(column);
            }
        }
        table.getItems().setAll(rows);
    }

    static int selected(TableView<Map<String, Object>> table, String column) {
        Map<String, Object> row = table.getSelectionModel().getSelectedItem();
        if (row == null) throw new IllegalStateException("Select a row first");
        return (Integer) row.get(column);
    }

    static void fill(ComboBox<Item> box, List<Map<String, Object>> rows) {
        box.getItems().setAll(rows.stream()
                .map(r -> new Item((Integer) r.get("id"), (String) r.get("label"))).toList());
    }

    static void select(ComboBox<Item> box, int id) {
        box.getItems().stream().filter(i -> i.id() == id).findFirst().ifPresent(box::setValue);
    }

    static int value(ComboBox<Item> box, String name) {
        if (box.getValue() == null) throw new IllegalStateException("Choose a " + name);
        return box.getValue().id();
    }

    static LocalDateTime dateTime(DatePicker date, TextField time) {
        if (date.getValue() == null) throw new IllegalStateException("Choose a date");
        return date.getValue().atTime(LocalTime.parse(time.getText().trim()));
    }
}
