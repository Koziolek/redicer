package pl.koziolekweb.redicer;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Created by BKuczynski on 2016-10-03.
 */
public sealed interface Dice {

	Roll roll();

}

sealed abstract class AbstractDice implements Dice {

	private final int pips;

	protected AbstractDice(int maxPips) {
		this.pips = maxPips;
	}

}

/**
 * This is common dice representation. It has from 1 to #maxPips pips and this is closed range of random values.
 */
final class CommonDice extends AbstractDice {

	protected CommonDice(int maxPips) {
		super(maxPips);
	}

	@Override
	public Roll roll() {
		return null;
	}
}

/**
 * This is constant modifier of dice. #maxPips is add OR subtract from roll.
 */
final class ConstDice extends AbstractDice {

	protected ConstDice(int maxPips) {
		super(maxPips);
	}

	@Override
	public Roll roll() {
		return null;
	}
}