package com.driveflow.controller;

import com.driveflow.service.ReservationService;
import java.time.LocalDateTime;
import java.util.Map;
import javafx.fxml.FXML;
import javafx.scene.control.*;

public class ReservationFormController {
    private final ReservationService service = new ReservationService();
    private Integer reservationId; // null = new reservation
    @FXML private ComboBox<Ui.Item> customerBox, vehicleBox;
    @FXML private DatePicker startDate, endDate;
    @FXML private TextField startTime, endTime;

    @FXML private void initialize() {
        Ui.run(() -> {
            Ui.fill(customerBox, service.customerOptions());
            Ui.fill(vehicleBox, service.vehicleOptions());
        });
    }

    /** Edit / reschedule an existing reservation. */
    void load(int id) {
        Ui.run(() -> {
            Map<String, Object> r = service.findById(id);
            reservationId = id;
            Ui.select(customerBox, (Integer) r.get("customer_id"));
            Ui.select(vehicleBox, (Integer) r.get("vehicle_id"));
            customerBox.setDisable(true);
            LocalDateTime start = (LocalDateTime) r.get("start_time");
            LocalDateTime end = (LocalDateTime) r.get("end_time");
            startDate.setValue(start.toLocalDate());
            startTime.setText(start.toLocalTime().toString());
            endDate.setValue(end.toLocalDate());
            endTime.setText(end.toLocalTime().toString());
        });
    }

    @FXML private void save() {
        Ui.run(() -> {
            int vehicle = Ui.value(vehicleBox, "vehicle");
            LocalDateTime start = Ui.dateTime(startDate, startTime);
            LocalDateTime end = Ui.dateTime(endDate, endTime);
            if (reservationId == null) {
                int id = service.create(Ui.value(customerBox, "customer"), vehicle, Session.employeeId, start, end);
                Ui.info("Reservation " + id + " created");
            } else {
                service.reschedule(reservationId, vehicle, start, end);
                Ui.info("Reservation updated");
            }
            customerBox.getScene().getWindow().hide();
        });
    }
}
