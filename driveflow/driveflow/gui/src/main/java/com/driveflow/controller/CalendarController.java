package com.driveflow.controller;

import com.driveflow.service.ReservationService;
import java.time.*;
import java.util.Map;
import javafx.scene.layout.*;
import javafx.fxml.FXML;
import javafx.scene.control.*;

public class CalendarController {
    private final ReservationService service = new ReservationService();
    private YearMonth month = YearMonth.now();
    @FXML private Label monthLabel;
    @FXML private GridPane grid;

    @FXML private void initialize() { draw(); }

    @FXML private void previous() { month = month.minusMonths(1); draw(); }

    @FXML private void next() { month = month.plusMonths(1); draw(); }

    private void draw() {
        Ui.run(() -> {
            var rows = service.search(null, month.atDay(1).atStartOfDay(),
                    month.plusMonths(1).atDay(1).atStartOfDay());
            monthLabel.setText(month.getMonth() + " " + month.getYear());
            grid.getChildren().clear();
            String[] names = {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};
            for (int i = 0; i < 7; i++) grid.add(new Label(names[i]), i, 0);

            int offset = month.atDay(1).getDayOfWeek().getValue() - 1;
            for (int day = 1; day <= month.lengthOfMonth(); day++) {
                LocalDateTime from = month.atDay(day).atStartOfDay();
                ListView<String> list = new ListView<>();
                for (Map<String, Object> r : rows) {
                    boolean touches = ((LocalDateTime) r.get("start_time")).isBefore(from.plusDays(1))
                            && ((LocalDateTime) r.get("end_time")).isAfter(from);
                    if (touches && !"CANCELLED".equals(r.get("status"))) {
                        list.getItems().add(r.get("registration_number") + " " + r.get("customer_name"));
                    }
                }
                list.setPrefSize(150, 90);
                int cell = offset + day - 1;
                grid.add(new VBox(new Label(String.valueOf(day)), list), cell % 7, cell / 7 + 1);
            }
        });
    }
}
