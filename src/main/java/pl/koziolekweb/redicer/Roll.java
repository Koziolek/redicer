package pl.koziolekweb.redicer;

import java.util.function.BinaryOperator;

/**
 * Created by BKuczynski on 2016-10-03.
 */
public class Roll {
}

class RollReducer implements BinaryOperator<Roll>{

	@Override
	public Roll apply(Roll roll, Roll roll2) {
		return new Roll();
	}
}