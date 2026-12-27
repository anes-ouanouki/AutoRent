package com.driveflow.controller;

import com.driveflow.service.RentalService;
import java.util.Map;
import javafx.fxml.FXML;
import javafx.scene.control.*;

public class ActiveRentalsController {
    private final RentalService service = new RentalService();
    @FXML private TableView<Map<String, Object>> table;

    @FXML private void initialize() { refresh(); }

    @FXML private void refresh() {
        Ui.run(() -> Ui.show(table, service.activeRentals()));
    }

    @FXML private void details() {
        Ui.run(() -> {
            int id = Ui.selected(table, "contract_id");
            ContractDetailsController screen = Ui.open("rentals/contract-details");
            screen.load(id);
        });
    }

    @FXML private void returnVehicle() {
        Ui.run(() -> {
            int id = Ui.selected(table, "contract_id");
            ReturnController form = Ui.open("rentals/return-form");
            form.load(id);
        });
    }
}
