package com.driveflow.controller;

import com.driveflow.service.*;
import java.math.BigDecimal;
import java.util.Map;
import javafx.fxml.FXML;
import javafx.scene.control.*;

public class PaymentController {
    private final PaymentService payments = new PaymentService();
    private final PricingService pricing = new PricingService();
    private int contractId;
    @FXML private Label balanceLabel;
    @FXML private TextField amountField;
    @FXML private ComboBox<String> methodBox;
    @FXML private TableView<Map<String, Object>> table;

    @FXML private void initialize() {
        methodBox.getItems().setAll("CASH", "CARD", "BANK_TRANSFER", "CHEQUE");
        methodBox.setValue("CASH");
    }

    void load(int id) {
        contractId = id;
        Ui.run(() -> {
            balanceLabel.setText("Contract " + id + " - remaining: " + pricing.bill(id).balance() + " DZD");
            Ui.show(table, payments.history(id));
        });
    }

    @FXML private void pay() {
        Ui.run(() -> {
            payments.pay(contractId, new BigDecimal(amountField.getText().trim()), methodBox.getValue());
            amountField.clear();
            load(contractId);
        });
    }
}
