package pl.koziolekweb.redicer;

/**
 * Created by BKuczynski on 2016-10-03.
 */
@FunctionalInterface
public interface RandomGenerator {

	int next(int max);
}
