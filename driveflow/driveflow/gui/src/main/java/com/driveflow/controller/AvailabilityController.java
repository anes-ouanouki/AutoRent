package com.driveflow.controller;

import com.driveflow.service.ReservationService;
import java.util.Map;
import javafx.fxml.FXML;
import javafx.scene.control.*;

public class AvailabilityController {
    private final ReservationService service = new ReservationService();
    @FXML private DatePicker startDate, endDate;
    @FXML private TextField startTime, endTime;
    @FXML private TableView<Map<String, Object>> table;

    @FXML private void search() {
        Ui.run(() -> Ui.show(table, service.availableVehicles(
                Ui.dateTime(startDate, startTime), Ui.dateTime(endDate, endTime))));
    }
}
