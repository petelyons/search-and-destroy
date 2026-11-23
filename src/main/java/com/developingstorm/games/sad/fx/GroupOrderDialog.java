package com.developingstorm.games.sad.fx;

import com.developingstorm.games.sad.GroupOrder;
import com.developingstorm.games.sad.GroupOrders;
import com.developingstorm.games.sad.Travel;
import com.developingstorm.games.sad.Unit;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * Orders for the units inside a Shift+drag rectangle. When the rectangle holds more than one kind
 * of unit (land, sea, air) the player ticks which kinds the order goes to.
 */
public class GroupOrderDialog extends Dialog<GroupOrderDialog.Choice> {

    /** The order picked and the units it goes to. */
    public record Choice(GroupOrder order, List<Unit> units) {}

    private final List<Unit> units;
    private final Map<Travel, CheckBox> kinds = new EnumMap<>(Travel.class);
    private final Map<GroupOrder, Button> buttons = new EnumMap<>(GroupOrder.class);

    public GroupOrderDialog(List<Unit> units) {
        this.units = units;
        setTitle("Group orders");
        setHeaderText(units.size() == 1 ? "1 unit selected" : units.size() + " units selected");

        VBox content = new VBox(10);
        content.setPadding(new Insets(10));

        Map<Travel, Integer> counts = GroupOrders.countByTravel(units);
        if (counts.size() > 1) {
            HBox row = new HBox(12);
            row.getChildren().add(new Label("Apply to:"));
            for (Map.Entry<Travel, Integer> e : counts.entrySet()) {
                CheckBox cb = new CheckBox(kindLabel(e.getKey()) + " (" + e.getValue() + ")");
                cb.setSelected(true);
                cb.selectedProperty().addListener((o, was, now) -> refresh());
                kinds.put(e.getKey(), cb);
                row.getChildren().add(cb);
            }
            content.getChildren().add(row);
        }

        HBox orders = new HBox(6);
        for (GroupOrder order : GroupOrder.values()) {
            Button b = new Button(order.label());
            b.setOnAction(e -> {
                setResult(new Choice(order, GroupOrders.appliesTo(order, chosen())));
                close();
            });
            buttons.put(order, b);
            orders.getChildren().add(b);
        }
        content.getChildren().add(orders);

        getDialogPane().setContent(content);
        getDialogPane().getButtonTypes().add(ButtonType.CANCEL);
        setResultConverter(bt -> null);
        refresh();
    }

    private static String kindLabel(Travel t) {
        switch (t) {
            case LAND:
                return "Land";
            case SEA:
                return "Sea";
            default:
                return "Air";
        }
    }

    private List<Unit> chosen() {
        if (kinds.isEmpty()) {
            return new ArrayList<>(units);
        }
        Set<Travel> on = EnumSet.noneOf(Travel.class);
        kinds.forEach((t, cb) -> {
            if (cb.isSelected()) {
                on.add(t);
            }
        });
        return GroupOrders.ofTravel(units, on);
    }

    /** An order is offered only if it means something to a ticked unit (Land: aircraft aloft). */
    private void refresh() {
        List<Unit> sel = chosen();
        buttons.forEach((order, b) -> b.setDisable(GroupOrders.appliesTo(order, sel).isEmpty()));
    }
}
