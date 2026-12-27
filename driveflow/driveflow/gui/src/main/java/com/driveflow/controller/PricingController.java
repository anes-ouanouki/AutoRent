package com.driveflow.controller;

import com.driveflow.service.PricingService;
import java.math.*;
import javafx.fxml.FXML;
import javafx.scene.control.*;

public class PricingController {
    private final PricingService pricing = new PricingService();
    private int contractId;
    @FXML private Label baseLabel, extraKmLabel, lateLabel, damageLabel, totalLabel, paidLabel, balanceLabel;

    void load(int id) {
        contractId = id;
        Ui.run(() -> {
            PricingService.Bill bill = pricing.bill(id);
            baseLabel.setText(money(bill.base()));
            extraKmLabel.setText(money(bill.extraKm()));
            lateLabel.setText(money(bill.latePenalty()));
            damageLabel.setText(money(bill.damages()));
            totalLabel.setText(money(bill.total()));
            paidLabel.setText(money(bill.paid()));
            balanceLabel.setText(money(bill.balance()));
        });
    }

    @FXML private void payment() {
        Ui.run(() -> {
            PaymentController screen = Ui.open("payments/payment");
            screen.load(contractId);
        });
    }

    private static String money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP) + " DZD";
    }
}
