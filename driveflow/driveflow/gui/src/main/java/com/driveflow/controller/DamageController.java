package com.driveflow.controller;

import com.driveflow.service.RentalService;
import java.math.BigDecimal;
import java.util.Map;
import javafx.fxml.FXML;
import javafx.scene.control.*;

public class DamageController {
    private final RentalService service = new RentalService();
    private int contractId;
    @FXML private Label contractLabel;
    @FXML private TextArea descriptionArea;
    @FXML private TextField repairField, chargeField;
    @FXML private TableView<Map<String, Object>> table;

    void load(int id) {
        contractId = id;
        contractLabel.setText("Damages of contract " + id);
        Ui.run(() -> Ui.show(table, service.damagesOf(id)));
    }

    @FXML private void save() {
        Ui.run(() -> {
            service.recordDamage(contractId, Session.employeeId, new RentalService.Damage(
                    descriptionArea.getText().trim(), new BigDecimal(repairField.getText().trim()),
                    new BigDecimal(chargeField.getText().trim())));
            descriptionArea.clear();
            load(contractId);
        });
    }
}
