package com.driveflow.controller;

import com.driveflow.service.RentalService;
import java.util.stream.Collectors;
import javafx.fxml.FXML;
import javafx.scene.control.*;

public class ContractDetailsController {
    private final RentalService service = new RentalService();
    private int contractId;
    @FXML private Label detailsLabel;

    void load(int id) {
        contractId = id;
        Ui.run(() -> detailsLabel.setText(service.contractDetails(id).entrySet().stream()
                .map(e -> e.getKey().replace('_', ' ') + ": " + (e.getValue() == null ? "-" : e.getValue()))
                .collect(Collectors.joining("\n"))));
    }

    @FXML private void damage() {
        Ui.run(() -> {
            DamageController form = Ui.open("damage/damage-report");
            form.load(contractId);
        });
    }

    @FXML private void pricing() {
        Ui.run(() -> {
            PricingController screen = Ui.open("payments/pricing-breakdown");
            screen.load(contractId);
        });
    }

    @FXML private void payment() {
        Ui.run(() -> {
            PaymentController screen = Ui.open("payments/payment");
            screen.load(contractId);
        });
    }
}
