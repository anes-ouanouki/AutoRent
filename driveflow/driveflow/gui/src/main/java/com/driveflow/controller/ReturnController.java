package com.driveflow.controller;

import com.driveflow.service.RentalService;
import java.math.BigDecimal;
import javafx.fxml.FXML;
import javafx.scene.control.*;

public class ReturnController {
    private final RentalService service = new RentalService();
    private int contractId;
    @FXML private Label contractLabel;
    @FXML private TextField mileageField, repairField, chargeField;
    @FXML private TextArea damageArea; // empty = no damage

    void load(int id) {
        contractId = id;
        Ui.run(() -> {
            var contract = service.contractDetails(id);
            contractLabel.setText("Contract " + id + " - " + contract.get("registration_number")
                    + " (pickup mileage " + contract.get("pickup_mileage") + ")");
        });
    }

    @FXML private void confirm() {
        Ui.run(() -> {
            RentalService.Damage damage = damageArea.getText().isBlank() ? null : new RentalService.Damage(
                    damageArea.getText().trim(), new BigDecimal(repairField.getText().trim()),
                    new BigDecimal(chargeField.getText().trim()));
            service.processReturn(contractId, Session.employeeId,
                    Integer.parseInt(mileageField.getText().trim()), damage);
            mileageField.getScene().getWindow().hide();
            PricingController screen = Ui.open("payments/pricing-breakdown");
            screen.load(contractId);
        });
    }
}
