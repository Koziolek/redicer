package pl.koziolekweb.redicer;

import javaslang.control.Either;

import java.text.ParseException;

/**
 * Created by BKuczynski on 2016-10-03.
 */
public enum Dices implements Dice {
	D2("d2"), D3("d3"), D4("d4"), D6("d6"), D8("d8"), D10("d10"), D12("d12"), D20("d20"), D30("d30"), D100("d100");


	private final Dice dice;

	Dices(String value) {
		Redicer redicer = Redicer.build();
		Either<ParseException, Dice> parse = redicer.parse(value);
		this.dice = parse.getOrElseThrow(()-> new RuntimeException(parse.getLeft()));
	}

	@Override
	public Roll roll() {
		return dice.roll();
	}
}
