package pl.koziolekweb.redicer;

/**
 * Created by BKuczynski on 2016-10-03.
 */
public enum Dices implements Dice {
	D2("d2"), D3("d3"), D4("d4"), D6("d6"), D8("d8"), D10("d10"), D12("d12"), D20("d20"), D30("d30"), D100("d100");


	Dices(String value) {
		// add implementation after implement #7
	}

	@Override
	public int roll() {
		return 0;
	}
}
