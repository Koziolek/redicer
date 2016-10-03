package pl.koziolekweb.redicer;

/**
 * Created by BKuczynski on 2016-10-03.
 */
public interface Dice {

	Roll roll();

}

class DiceImpl implements Dice {

	private final Redicer redicer;
	private final int size;

	DiceImpl(String dice, Redicer redicer) {
		this.size = redicer.parse(dice);
		this.redicer = redicer;
	}

	@Override
	public Roll roll() {
		return redicer.roll("d" + size);
	}
}

class ConstDice implements Dice{

	private final int mod  ;

	ConstDice(int mod) {
		this.mod = mod;
	}

	@Override
	public Roll roll() {
		return new Roll();
	}
}