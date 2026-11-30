package pl.koziolekweb.redicer;

/**
 * Created by BKuczynski on 2016-10-03.
 */
public interface Redicer {

	Roll roll(String rollDescription);

	Roll roll(Dice dice);

	Bucket bucket();

}
