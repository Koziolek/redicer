package pl.koziolekweb.redicer;

import javaslang.control.Either;

import java.text.ParseException;

/**
 * Created by BKuczynski on 2016-10-03.
 */
public class RedicerBuilder {

	private RandomGenerator generator;

	private RedicerBuilder() {
	}

	public static RedicerBuilder newRedicer() {
		return new RedicerBuilder();
	}

	public RedicerBuilder withRandomGenerator(RandomGenerator generator) {
		this.generator = generator;
		return this;
	}

	public Redicer build() {
		return new RedicerImpl(generator);
	}

	private class RedicerImpl implements Redicer {

		private final RandomGenerator generator;

		public RedicerImpl(RandomGenerator generator) {
			this.generator = generator;
		}

		@Override
		public Roll roll(String rollDescription) {
			return null;
		}

		@Override
		public Roll roll(Dice dice) {
			return null;
		}

		@Override
		public Bucket bucket() {
			return null;
		}

		@Override
		public Either<ParseException, Dice> parse(String dice) {
			return Either.left(new ParseException("UnSupported", 0));
		}
	}
}
