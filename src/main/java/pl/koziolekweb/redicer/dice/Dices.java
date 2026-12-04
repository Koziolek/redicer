package pl.koziolekweb.redicer.dice;

/** Predefined dice which can be bought in the real world. */
public final class Dices {

    /** Die with 2 pips. */
    public static final CommonDice D2 = new CommonDice(2);

    /** Die with 3 pips. */
    public static final CommonDice D3 = new CommonDice(3);

    /** Die with 4 pips. */
    public static final CommonDice D4 = new CommonDice(4);

    /** Die with 6 pips. */
    public static final CommonDice D6 = new CommonDice(6);

    /** Die with 8 pips. */
    public static final CommonDice D8 = new CommonDice(8);

    /** Die with 10 pips. */
    public static final CommonDice D10 = new CommonDice(10);

    /** Die with 12 pips. */
    public static final CommonDice D12 = new CommonDice(12);

    /** Die with 20 pips. */
    public static final CommonDice D20 = new CommonDice(20);

    /** Die with 100 pips. */
    public static final CommonDice D100 = new CommonDice(100);

    private Dices() {}
}
