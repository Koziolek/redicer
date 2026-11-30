package pl.koziolekweb.redicer;

import java.util.Collection;
import java.util.LinkedList;
import java.util.List;
import java.util.function.BinaryOperator;

/** Created by BKuczynski on 2016-10-03. */
public class Roll {

    private final List<Dice> dices = new LinkedList<>();

    Roll(Collection<Dice> dices) {
        dices.addAll(dices);
    }

    Roll(Dice dice) {
        dices.add(dice);
    }

    Roll(Roll other) {
        dices.addAll(other.dices);
    }

    public List<Dice> results() {
        return List.of((Dice[]) dices.toArray());
    }
}

class RollReducer implements BinaryOperator<Roll> {

    @Override
    public Roll apply(Roll roll, Roll roll2) {
        final List<Dice> results = roll.results();
        results.addAll(roll2.results());
        return new Roll(results);
    }
}
