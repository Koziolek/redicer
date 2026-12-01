package pl.koziolekweb.redicer;

import io.vavr.control.Either;
import java.text.ParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Parser of dice descriptions such as {@code "2d6 + 1d4 - 1"}.
 *
 * <pre>
 * description = term { ("+" | "-") term }    the first term may have a sign
 * term        = [count] ("d" | "k") pips     dice; they cannot be subtracted
 *             | number                       constant modifier
 * </pre>
 *
 * <p>The letters are case insensitive; {@code k} is the Polish notation ("2k10"). Whitespace is
 * allowed around the terms and the signs. A missing count means one die. A description may contain
 * at most {@value #MAX_DICE} dice.
 *
 * <p>An instance is a cursor over one description and is used once.
 */
final class DiceStringParser {

    static final int MAX_DICE = 1_000;

    /** The magnitude of {@link Integer#MIN_VALUE}, the biggest number which can be valid. */
    private static final long MAX_NUMBER = -(long) Integer.MIN_VALUE;

    private final String description;
    private int position;
    private int diceCount;

    private DiceStringParser(String description) {
        this.description = Objects.requireNonNull(description, "description");
    }

    /** Parses a description of any number of dice and modifiers, in the order of writing. */
    static Either<ParseException, List<Dice>> parseBucket(String description) {
        var parser = new DiceStringParser(description);
        try {
            return Either.right(parser.bucket());
        } catch (ParseException e) {
            return Either.left(e);
        }
    }

    /** Parses a description of a single die: {@code "d6"} or {@code "1d6"}. */
    static Either<ParseException, CommonDice> parseDice(String description) {
        var parser = new DiceStringParser(description);
        try {
            return Either.right(parser.singleDie());
        } catch (ParseException e) {
            return Either.left(e);
        }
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
            return Collections.nCopies((int) number, new CommonDice(pips()));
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

    private boolean atDieLetter() {
        return !atEnd() && "dDkK".indexOf(description.charAt(position)) >= 0;
    }

    private static ParseException error(String reason, int position) {
        return new ParseException(reason, position);
    }
}
