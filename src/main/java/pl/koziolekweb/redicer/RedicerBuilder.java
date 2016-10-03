package pl.koziolekweb.redicer;

/**
 * Created by BKuczynski on 2016-10-03.
 */
public class RedicerBuilder {

	private class RedicerImpl implements Redicer{

		private final RandomGenerator generator;

		public RedicerImpl(RandomGenerator generator) {
			this.generator = generator;
		}

		@Override
		public Roll roll(String rollDescription) {
			return null;
		}

		@Override
		public Bucket bucket() {
			return null;
		}
	}


	private RandomGenerator generator;

	private RedicerBuilder(){}

	public static RedicerBuilder newRedicer(){
		return new RedicerBuilder();
	}

	public RedicerBuilder withRandomGenerator(RandomGenerator generator){
		this.generator = generator;
		return this;
	}

	public Redicer build(){
		return new RedicerImpl(generator);
	}
}
