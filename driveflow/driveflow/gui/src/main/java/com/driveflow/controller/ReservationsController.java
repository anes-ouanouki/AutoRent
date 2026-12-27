package com.driveflow.controller;

import com.driveflow.service.ReservationService;
import java.util.Map;
import javafx.fxml.FXML;
import javafx.scene.control.*;

public class ReservationsController {
    private final ReservationService service = new ReservationService();
    @FXML private TextField searchField;
    @FXML private DatePicker fromDate, toDate;
    @FXML private TableView<Map<String, Object>> table;

    @FXML private void initialize() { refresh(); }

    @FXML private void refresh() {
        Ui.run(() -> Ui.show(table, service.search(searchField.getText(),
                fromDate.getValue() == null ? null : fromDate.getValue().atStartOfDay(),
                toDate.getValue() == null ? null : toDate.getValue().plusDays(1).atStartOfDay())));
    }

    @FXML private void create() {
        Ui.run(() -> Ui.open("reservations/reservation-form"));
    }

    @FXML private void edit() {
        Ui.run(() -> {
            int id = Ui.selected(table, "reservation_id");
            ReservationFormController form = Ui.open("reservations/reservation-form");
            form.load(id);
        });
    }

    @FXML private void cancel() {
        Ui.run(() -> {
            int id = Ui.selected(table, "reservation_id");
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION, "Cancel reservation " + id + "?");
            if (confirm.showAndWait().filter(ButtonType.OK::equals).isPresent()) {
                service.cancel(id);
                refresh();
            }
        });
    }

    @FXML private void pickup() {
        Ui.run(() -> {
            int id = Ui.selected(table, "reservation_id");
            PickupController form = Ui.open("rentals/pickup-form");
            form.load(id);
        });
    }

    @FXML private void calendar() { Ui.run(() -> Ui.open("reservations/calendar")); }

    @FXML private void availability() { Ui.run(() -> Ui.open("reservations/availability")); }
}
