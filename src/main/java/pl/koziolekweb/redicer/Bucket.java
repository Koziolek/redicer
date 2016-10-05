package pl.koziolekweb.redicer;

import javaslang.control.Either;

import java.text.ParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * Created by BKuczynski on 2016-10-03.
 */
public interface Bucket {

	Roll roll();

	BucketInfo getMetadata();

	class BucketBuilder{

		private final Redicer redicer;
		private final List<Dice> dices;

		private BucketBuilder(Redicer redicer) {
			this.dices = new ArrayList<>();
			this.redicer = redicer;
		}

		public static BucketBuilder newBucketBuilder(Redicer redicer){
			return new BucketBuilder(redicer);
		}

		public BucketBuilder add(Dice dice, Dice...more){
			dices.add(dice);
			return this;
		}

		public BucketBuilder add(String dice){
			Either<ParseException, Dice> parse = redicer.parse(dice);
			dices.add(parse.getOrElseThrow(()->new RuntimeException(parse.getLeft())));
			return this;
		}

		public Bucket build(){
			return new BucketImpl(dices);
		}
	}
}


class BucketImpl implements Bucket{

	private final List<Dice> dices;

	BucketImpl(List<Dice> dices) {
		this.dices = dices;
	}

	@Override
	public Roll roll() {
		return dices.stream().map(Dice::roll).reduce(new Roll(), new RollReducer());
	}

	@Override
	public BucketInfo getMetadata() {
		return null;
	}
}