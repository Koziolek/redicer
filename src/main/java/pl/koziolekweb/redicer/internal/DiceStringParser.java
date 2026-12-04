package pl.koziolekweb.redicer.internal;

import io.vavr.control.Either;
import java.text.ParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import pl.koziolekweb.redicer.dice.CommonDice;
import pl.koziolekweb.redicer.dice.Dice;
import pl.koziolekweb.redicer.dice.ExplodingDice;

/**
 * Parser of dice descriptions such as {@code "2d6 + 1d4 - 1"}.
 *
 * <pre>
 * description = term { ("+" | "-") term }    the first term may have a sign
 * roll        = description [threshold]       parseRoll only, for example "3d6+1 4+"
 * term        = [count] ("d" | "k") pips ["!" [min "+"]]
 *                                            dice; they cannot be subtracted; "!" explodes
 *             | number                       constant modifier
 * </pre>
 *
 * <p>The letters are case insensitive; {@code k} is the Polish notation ("2k10"). Whitespace is
 * allowed around the terms and the signs. A missing count means one die. A description may contain
 * at most {@value #MAX_DICE} dice.
 *
 * <p>An instance is a cursor over one description and is used once.
 */
public final class DiceStringParser {

    static final int MAX_DICE = 1_000;

    /** The magnitude of {@link Integer#MIN_VALUE}, the biggest number which can be valid. */
    private static final long MAX_NUMBER = -(long) Integer.MIN_VALUE;

    private final String description;
    private int position;
    private int diceCount;
    private boolean thresholdAllowed;
    private Integer rollThreshold;

    /**
     * The result of {@link #parseRoll(String)}.
     *
     * @param dices the dice and modifiers, in the order of writing
     * @param threshold the threshold at the end of the description, if there was one
     */
    public record ParsedRoll(List<Dice> dices, Optional<Integer> threshold) {}

    private DiceStringParser(String description) {
        this.description = Objects.requireNonNull(description, "description");
    }

    /**
     * Parses a description of any number of dice and modifiers, in the order of writing.
     *
     * @param description the text to parse
     * @return the dice, or the first error with its position
     */
    public static Either<ParseException, List<Dice>> parseBucket(String description) {
        var parser = new DiceStringParser(description);
        try {
            return Either.right(parser.bucket());
        } catch (ParseException e) {
            return Either.left(e);
        }
    }

    /**
     * Parses a description of dice and modifiers with an optional threshold at the end, separated
     * by whitespace: {@code "3d6+1 4+"}.
     *
     * @param description the text to parse
     * @return the dice and the threshold, or the first error with its position
     */
    public static Either<ParseException, ParsedRoll> parseRoll(String description) {
        var parser = new DiceStringParser(description);
        parser.thresholdAllowed = true;
        try {
            var dices = parser.bucket();
            return Either.right(new ParsedRoll(dices, Optional.ofNullable(parser.rollThreshold)));
        } catch (ParseException e) {
            return Either.left(e);
        }
    }

    /**
     * Parses a description of a single die: {@code "d6"} or {@code "1d6"}.
     *
     * @param description the text to parse
     * @return the die, or the first error with its position
     */
    public static Either<ParseException, CommonDice> parseDice(String description) {
        var parser = new DiceStringParser(description);
        try {
            return Either.right(parser.singleDie());
        } catch (ParseException e) {
            return Either.left(e);
        }
    }

    /**
     * Parses a threshold such as {@code "4+"}: a number greater than 0 and a plus, which means that
     * a die has to roll that number or more.
     *
     * @param description the text to parse
     * @return the threshold, or the first error with its position
     */
    public static Either<ParseException, Integer> parseThreshold(String description) {
        var parser = new DiceStringParser(description);
        try {
            return Either.right(parser.threshold());
        } catch (ParseException e) {
            return Either.left(e);
        }
    }

    private int threshold() throws ParseException {
        skipWhitespace();
        var start = position;
        if (!atDigit()) {
            throw error("expected the threshold", start);
        }
        var value = number();
        if (value < 1 || value > Integer.MAX_VALUE) {
            throw error("the threshold must be from 1 to " + Integer.MAX_VALUE, start);
        }
        skipWhitespace();
        if (atEnd() || description.charAt(position) != '+') {
            throw error("expected '+' after the threshold", position);
        }
        position++;
        skipWhitespace();
        if (!atEnd()) {
            throw error("expected the end of the threshold", position);
        }
        return (int) value;
    }

    private List<Dice> bucket() throws ParseException {
        var dices = new ArrayList<Dice>();
        skipWhitespace();
        var negative = false;
        if (atSign()) {
            negative = readSign();
        }
        dices.addAll(term(negative));
        skipWhitespace();
        while (!atEnd()) {
            if (thresholdAllowed && atDigit()) {
                rollThreshold = threshold();
                break;
            }
            if (!atSign()) {
                throw error("expected '+' or '-'", position);
            }
            negative = readSign();
            dices.addAll(term(negative));
            skipWhitespace();
        }
        return List.copyOf(dices);
    }

    private CommonDice singleDie() throws ParseException {
        skipWhitespace();
        var start = position;
        var count = atDigit() ? number() : 1;
        if (!atDieLetter() || count != 1) {
            throw error("expected a single die", start);
        }
        position++;
        var die = new CommonDice(pips());
        skipWhitespace();
        if (!atEnd()) {
            throw error("expected a single die", position);
        }
        return die;
    }

    private List<Dice> term(boolean negative) throws ParseException {
        var start = position;
        var hasNumber = atDigit();
        var number = hasNumber ? number() : 1;
        if (atDieLetter()) {
            if (negative) {
                throw error("dice cannot be subtracted", start);
            }
            if (number < 1) {
                throw error("the number of dice must be greater than 0", start);
            }
            if (number > MAX_DICE - diceCount) {
                throw error("more than " + MAX_DICE + " dice", start);
            }
            diceCount += (int) number;
            position++;
            var die = new CommonDice(pips());
            if (atExclamation()) {
                var exploding = new ExplodingDice(die, explosionMinimum(die.pips()));
                return Collections.nCopies((int) number, exploding);
            }
            return Collections.nCopies((int) number, die);
        }
        if (!hasNumber) {
            throw error("expected dice or a number", start);
        }
        var value = negative ? -number : number;
        if (value > Integer.MAX_VALUE) {
            throw error("the number is too big", start);
        }
        return List.of(Dice.constant((int) value));
    }

    /** Reads {@code !} and an optional minimum such as {@code 5+}; no minimum means the pips. */
    private int explosionMinimum(int pips) throws ParseException {
        position++;
        if (!atDigit()) {
            return pips;
        }
        var start = position;
        var minimum = number();
        if (minimum < 1 || minimum > pips) {
            throw error("the explosion minimum must be from 1 to " + pips, start);
        }
        if (atEnd() || description.charAt(position) != '+') {
            throw error("expected '+' after the explosion minimum", position);
        }
        position++;
        return (int) minimum;
    }

    private int pips() throws ParseException {
        var start = position;
        if (!atDigit()) {
            throw error("expected the number of pips", start);
        }
        var pips = number();
        if (pips < 1 || pips > Integer.MAX_VALUE) {
            throw error("the number of pips must be from 1 to " + Integer.MAX_VALUE, start);
        }
        return (int) pips;
    }

    private long number() throws ParseException {
        var start = position;
        long number = 0;
        while (atDigit()) {
            number = number * 10 + description.charAt(position++) - '0';
            if (number > MAX_NUMBER) {
                throw error("the number is too big", start);
            }
        }
        return number;
    }

    /** Reads a sign and the whitespace after it; true for a minus. */
    private boolean readSign() {
        var negative = description.charAt(position++) == '-';
        skipWhitespace();
        return negative;
    }

    private void skipWhitespace() {
        while (!atEnd() && Character.isWhitespace(description.charAt(position))) {
            position++;
        }
    }

    private boolean atEnd() {
        return position >= description.length();
    }

    private boolean atSign() {
        return !atEnd() && "+-".indexOf(description.charAt(position)) >= 0;
    }

    private boolean atDigit() {
        return !atEnd()
                && description.charAt(position) >= '0'
                && description.charAt(position) <= '9';
    }

    private boolean atExclamation() {
        return !atEnd() && description.charAt(position) == '!';
    }

    private boolean atDieLetter() {
        return !atEnd() && "dDkK".indexOf(description.charAt(position)) >= 0;
    }

    private static ParseException error(String reason, int position) {
        return new LightParseException(reason, position);
    }

    /**
     * A {@link ParseException} without a stack trace. The parser returns its errors as values, and
     * {@code reason} and {@code position} say all about them, so filling in the stack trace (about
     * 1 us per error) is a waste.
     */
    private static final class LightParseException extends ParseException {
        private static final long serialVersionUID = 1L;

        LightParseException(String reason, int position) {
            super(reason, position);
        }

        @Override
        public synchronized Throwable fillInStackTrace() {
            return this;
        }
    }
}
