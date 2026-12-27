package com.driveflow.controller;

import com.driveflow.service.RentalService;
import javafx.fxml.FXML;
import javafx.scene.control.*;

public class PickupController {
    private final RentalService service = new RentalService();
    private int reservationId;
    @FXML private Label reservationLabel;
    @FXML private ComboBox<Ui.Item> licenseBox;
    @FXML private TextField mileageField;

    void load(int id) {
        reservationId = id;
        Ui.run(() -> {
            reservationLabel.setText("Reservation " + id);
            Ui.fill(licenseBox, service.licenseOptions(id));
            mileageField.setText(String.valueOf(service.vehicleMileage(id)));
        });
    }

    @FXML private void confirm() {
        Ui.run(() -> {
            int contract = service.pickup(reservationId, Ui.value(licenseBox, "license"),
                    Session.employeeId, Integer.parseInt(mileageField.getText().trim()));
            Ui.info("Contract " + contract + " created");
            mileageField.getScene().getWindow().hide();
        });
    }
}
