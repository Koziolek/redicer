package pl.koziolekweb.redicer;

import javaslang.control.Either;

import java.text.ParseException;

/**
 * Created by BKuczynski on 2016-10-03.
 */
public interface Redicer {

	/**
	 * Build Redicer with default configuration.
	 * @return
	 */
	static Redicer build(){

		return null;
	}

	Roll roll(String rollDescription);

	Roll roll(Dice dice);

	Bucket bucket();

	Either<ParseException, Dice> parse(String dice);
}
