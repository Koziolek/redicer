package pl.koziolekweb.redicer;

/**
 * Created by BKuczynski on 2016-10-03.
 */
public interface Redicer {

	/**
	 * Build Redicer with default configuration.
	 * @return
	 */
	default Redicer build(){

		return null;
	}

	Roll roll(String rollDescription);

	Bucket bucket();

	int parse(String dice);
}
