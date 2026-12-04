package pl.koziolekweb.redicer.result;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.ToIntFunction;
import java.util.stream.IntStream;
import pl.koziolekweb.redicer.dice.CommonDice;

/**
 * Immutable result of a roll.
 *
 * @param dices the rolled dice with their values, without constant modifiers
 * @param constantPart the sum of the constant modifiers; zero if the roll has a threshold, because
 *     then the modifiers are already a part of the value of every die
 * @param threshold the threshold of the roll; a die with a value equal to or higher than it is a
 *     success
 * @param truncated true if an exploding die reached the limit of explosions and the rest of its
 *     chain was cut; the dice of the explosions are in {@code dices}, after the die which exploded
 * @param parts the results of the buckets inserted into the bucket, each with its own threshold,
 *     constant modifiers and criticals; empty for a roll without nested buckets. The total, the
 *     successes, the criticals and the counts cover the own dice and the parts, while {@code
 *     dices}, {@code constantPart} and {@code threshold} are the own ones
 */
public record RollResult(
        List<DieResult> dices,
        int constantPart,
        Optional<Integer> threshold,
        boolean truncated,
        List<RollResult> parts) {

    /**
     * Copies the dice and the parts and checks that the total fits in an {@code int}.
     *
     * @throws ArithmeticException if the total does not fit in an {@code int}
     */
    public RollResult {
        dices = List.copyOf(dices);
        parts = List.copyOf(parts);
        Objects.requireNonNull(threshold, "threshold");
        Math.toIntExact(totalWithParts(dices, constantPart, parts));
    }

    /**
     * Creates the result of a roll without nested buckets.
     *
     * @param dices the rolled dice with their values, without constant modifiers
     * @param constantPart the sum of the constant modifiers
     * @param threshold the threshold of the roll
     * @param truncated true if an exploding die was cut
     * @throws ArithmeticException if the total does not fit in an {@code int}
     */
    public RollResult(
            List<DieResult> dices,
            int constantPart,
            Optional<Integer> threshold,
            boolean truncated) {
        this(dices, constantPart, threshold, truncated, List.of());
    }

    /**
     * Creates the result of a roll which was not cut.
     *
     * @param dices the rolled dice with their values, without constant modifiers
     * @param constantPart the sum of the constant modifiers
     * @param threshold the threshold of the roll
     * @throws ArithmeticException if the total does not fit in an {@code int}
     */
    public RollResult(List<DieResult> dices, int constantPart, Optional<Integer> threshold) {
        this(dices, constantPart, threshold, false);
    }

    /**
     * Creates the result of a roll without a threshold.
     *
     * @param dices the rolled dice with their values, without constant modifiers
     * @param constantPart the sum of the constant modifiers
     * @throws ArithmeticException if the total does not fit in an {@code int}
     */
    public RollResult(List<DieResult> dices, int constantPart) {
        this(dices, constantPart, Optional.empty());
    }

    /**
     * Returns the total of the roll.
     *
     * @return the sum of the values of the dice and the constant part, and the totals of the parts
     */
    public int sum() {
        return Math.toIntExact(totalWithParts(dices, constantPart, parts));
    }

    /**
     * Returns true if a success can be told: the roll has a threshold, or any of its parts has one.
     *
     * @return true if {@link #successes()} does not throw
     */
    public boolean hasThreshold() {
        return threshold.isPresent() || parts.stream().anyMatch(RollResult::hasThreshold);
    }

    /**
     * Returns true if an exploding die of the roll or of any of its parts reached the limit of
     * explosions.
     *
     * @return true if a chain of explosions was cut
     */
    public boolean truncated() {
        return truncated || parts.stream().anyMatch(RollResult::truncated);
    }

    /**
     * Returns the dice which are a success: those whose value reached the threshold, and the
     * critical hits whatever their value; a critical miss is never a success.
     *
     * @return the successful dice, in the order of rolling; with parts, first the own dice, then
     *     the dice of the parts which have a threshold (a part without one is skipped)
     * @throws IllegalStateException if neither the roll nor any of its parts has a threshold
     */
    public List<DieResult> successes() {
        requireThreshold();
        return select(true);
    }

    /**
     * Returns the number of dice whose value reached the threshold.
     *
     * @return the number of successes
     * @throws IllegalStateException if neither the roll nor any of its parts has a threshold
     */
    public int successCount() {
        return successes().size();
    }

    /**
     * Returns the dice which are not a success: those whose value did not reach the threshold, and
     * the critical misses whatever their value; a critical hit is never a failure.
     *
     * @return the failed dice, in the order of rolling; with parts, first the own dice, then the
     *     dice of the parts which have a threshold (a part without one is skipped)
     * @throws IllegalStateException if neither the roll nor any of its parts has a threshold
     */
    public List<DieResult> failures() {
        requireThreshold();
        return select(false);
    }

    /**
     * Returns the critical hits. It does not need a threshold, and it is empty unless the roll
     * declared critical hits.
     *
     * @return the dice with a critical hit, in the order of rolling
     */
    public List<DieResult> criticalHits() {
        return withCritical(Critical.HIT);
    }

    /**
     * Returns the critical misses. It does not need a threshold, and it is empty unless the roll
     * declared critical misses.
     *
     * @return the dice with a critical miss, in the order of rolling
     */
    public List<DieResult> criticalMisses() {
        return withCritical(Critical.MISS);
    }

    private List<DieResult> withCritical(Critical critical) {
        return allDices().stream().filter(die -> die.critical() == critical).toList();
    }

    /** The own dice followed by the dice of the parts. */
    private List<DieResult> allDices() {
        if (parts.isEmpty()) {
            return dices;
        }
        var all = new ArrayList<>(dices);
        parts.forEach(part -> all.addAll(part.allDices()));
        return all;
    }

    private List<DieResult> select(boolean success) {
        var selected = new ArrayList<DieResult>();
        threshold.ifPresent(
                limit ->
                        dices.stream()
                                .filter(die -> isSuccess(die, limit) == success)
                                .forEach(selected::add));
        for (RollResult part : parts) {
            if (part.hasThreshold()) {
                selected.addAll(part.select(success));
            }
        }
        return selected;
    }

    private static boolean isSuccess(DieResult die, int limit) {
        return switch (die.critical()) {
            case HIT -> true;
            case MISS -> false;
            case NONE -> die.value() >= limit;
        };
    }

    /**
     * Counts the dice by their kind and value. The outer key is the kind of the die ({@link
     * CommonDice}, which holds the number of pips), the inner key is a value. For every kind all
     * values from 1 up to its pips (or up to the highest value of that kind, if the modifiers
     * raised it) are keys, also with a count of zero. Dice of different kinds are never counted
     * together.
     *
     * @return an unmodifiable map, sorted by the pips, from a kind of die to an unmodifiable map,
     *     sorted by the value, from a value to the number of dice with it; empty if there are no
     *     dice
     */
    public Map<CommonDice, Map<Integer, Integer>> countsByValue() {
        return counts(DieResult::value);
    }

    /**
     * Counts the dice by their kind and the natural value: the one which was drawn, before the
     * modifiers ({@link DieResult#rolled()}). It has the shape of {@link #countsByValue()}: for
     * every kind all values from 1 up to its pips are keys, also with a count of zero, and dice of
     * different kinds are never counted together. The dice of explosions are counted too.
     *
     * @return an unmodifiable map, sorted by the pips, from a kind of die to an unmodifiable map,
     *     sorted by the value, from a drawn value to the number of dice with it; empty if there are
     *     no dice
     */
    public Map<CommonDice, Map<Integer, Integer>> natural() {
        return counts(DieResult::rolled);
    }

    private Map<CommonDice, Map<Integer, Integer>> counts(ToIntFunction<DieResult> valueOf) {
        var counts =
                new TreeMap<CommonDice, Map<Integer, Integer>>(
                        Comparator.comparingInt(CommonDice::pips));
        var dices = allDices();
        for (DieResult die : dices) {
            counts.computeIfAbsent(die.die(), kind -> new TreeMap<>());
        }
        counts.forEach(
                (kind, values) -> {
                    var highest =
                            dices.stream()
                                    .filter(die -> die.die().equals(kind))
                                    .mapToInt(die -> Math.max(kind.pips(), valueOf.applyAsInt(die)))
                                    .max()
                                    .orElse(kind.pips());
                    IntStream.rangeClosed(1, highest).forEach(value -> values.put(value, 0));
                });
        for (DieResult die : dices) {
            counts.get(die.die()).merge(valueOf.applyAsInt(die), 1, Integer::sum);
        }
        counts.replaceAll((kind, values) -> Collections.unmodifiableMap(values));
        return Collections.unmodifiableMap(counts);
    }

    private void requireThreshold() {
        if (!hasThreshold()) {
            throw new IllegalStateException("the roll has no threshold");
        }
    }

    private static long totalWithParts(
            List<DieResult> dices, int constantPart, List<RollResult> parts) {
        return dices.stream().mapToLong(DieResult::value).sum()
                + constantPart
                + parts.stream().mapToLong(RollResult::sum).sum();
    }
}
