# redicer

Dice library for java applications

## Trivia

When we develop a game we need dices. In strategy games, RPGs, battle etc. we just need to throw 2d6+2 and check is troll dead. Redicer is small library that helps us to kill trolls.

## Requirements

Java 25. Runtime dependencies: [vavr](https://vavr.io) (`Either`, `Try`) and `slf4j-api`.

## Installation

Redicer is available in [Maven Central](https://central.sonatype.com/artifact/pl.koziolekweb/redicer). Add the dependency to your `pom.xml`:

```xml
<dependency>
    <groupId>pl.koziolekweb</groupId>
    <artifactId>redicer</artifactId>
    <version>1.0.0</version>
</dependency>
```

## Packages

| Package | Content |
|---|---|
| `pl.koziolekweb.redicer` | `Redicer`, `Roll`, `Bucket`, `Cascade` |
| `pl.koziolekweb.redicer.dice` | `Dice`, `CommonDice`, `ConstDice`, `ExplodingDice`, `Dices` |
| `pl.koziolekweb.redicer.random` | `RandomProvider`, `DiceRandom` |
| `pl.koziolekweb.redicer.result` | `RollResult`, `OppositeRollResult`, `CascadeRollResult`, `DieResult`, `Critical`, `RollError`, `RollException` |

`pl.koziolekweb.redicer.internal` is not a part of the API and may change in any version.

## Usage

In Java it is easy:

```java
Redicer redicer = Redicer.build(); // default configuration

Either<RollError, RollResult> outcome = redicer.roll("2d6 + 2").roll();

RollResult resultMeta = outcome.get(); // throws if the outcome is an error

int result = resultMeta.sum();
int numberOfDices = resultMeta.dices().size();
int constantPart = resultMeta.constantPart();
```

Every entry of `resultMeta.dices()` holds a die and the value drawn for it.

### Errors

A roll does not throw on a wrong description. It returns `Either` from [vavr](https://vavr.io) with a `RollError` on the left side:

  - `InvalidDescription` - the text could not be read; it knows the position of the problem,
  - `AlreadyRolled` - a `Roll` was used again,
  - `Overflow` - the result does not fit in an `int`,
  - `Combined` - the sum of two errors, when both sides of an opposite roll fail.

```java
String text = redicer.roll("2d6 - d4")
                     .roll()
                     .fold(RollError::message, ok -> String.valueOf(ok.sum()));
```

Wrong arguments in Java code, such as `Dice.of(0)`, throw `IllegalArgumentException`.

### Description syntax

  - dice are written as `2d6`; `k` may be used instead of `d` (`2k6`), case does not matter,
  - `d6` means one die,
  - terms are joined with `+` and `-`, in any order: `2d6 + 1d4 - 1`,
  - dice cannot be subtracted,
  - `!` after the die makes it explode: `2d6!`, or on a minimum: `2d6!5+`,
  - one description may contain at most 1000 dice,
  - a threshold may end the description, after whitespace: `3d6+1 4+` (for `Redicer.roll` and `Redicer.opposite`).

### One-off roll

A `Roll` is a cup of dice thrown once. Ask `redicer` for a new one every time.

```java
Roll cup = redicer.roll(Dices.D20);

cup.roll(); // the result
cup.roll(); // RollError.AlreadyRolled
```

### Custom generator

By default (`RandomProvider.threadLocal()`) Redicer uses `ThreadLocalRandom` to generate random numbers, but you could use your own generator. A `RandomProvider` returns a `DiceRandom`, whose `nextInt(min, max)` draws from the range including both `min` and `max`.

```java
RandomProvider alwaysMax = () -> (min, max) -> max;

Redicer redicer = Redicer.withRandomProvider(alwaysMax).build();
```

If a `Redicer` is shared between threads, the generator has to be thread safe.

### Predefined dices

In class `Dices` we have some predefined dices.

  - D2
  - D3
  - D4
  - D6
  - D8
  - D10
  - D12
  - D20
  - D100

All those dices could be bought in the real world. Except d100 it is hard to throw.

Other dice can be made with `Dice.of(7)` or read from text. `Dice.constant(2)` is a constant modifier and `Dice.exploding(6)` (or `Dice.exploding(6, 5)`) an exploding die; they can be rolled alone with `redicer.roll(dice)`:

```java
Either<RollError, CommonDice> die = redicer.dice("d6");
```

### Composing dices

A `Bucket` is a roll which you define once and use many times, for example the attack of a character. It cannot be changed: adding to it gives a new bucket.

```java
Bucket attack = redicer.bucket().dice(2, Dices.D6).cons(2);
Bucket sameAttack = redicer.bucket().dice("2d6").cons(2);

Either<RollError, RollResult> first = attack.roll();
Either<RollError, RollResult> second = attack.roll();
```

### Threshold

A bucket may have a threshold: a die with a value equal to or higher than it is a success. The threshold is given as text (`"4+"`) or as a number. Constant modifiers of such a bucket change the value of every die, never below 1, and not the total.

```java
var bucket = redicer.bucket().dice("2d6").cons(2).threshold("4+");
// the same: .threshold(4)

RollResult result = bucket.roll().get();

result.successes(); // dice with a value of 4 or more, modifier included
result.failures();  // the other dice
result.threshold(); // Optional[4]; Optional.empty for a bucket without threshold
```

Every `DieResult` has the drawn `rolled()` value and the `value()` after the modifier. A wrong threshold, like a wrong description, does not throw: the bucket keeps the first error and `roll()` returns it. `successes()` and `failures()` of a result without a threshold throw `IllegalStateException`.

A threshold may also end a description, after whitespace: `"3d6+1 4+"` rolls three dice, adds 1 to each and counts the dice with 4 or more. The same works in `Redicer.roll(String)` and `Redicer.opposite(String, String)`.

```java
RollResult result = redicer.roll("3d6+1 4+").roll().get();

result.successCount(); // the number of dice with a value of 4 or more
result.sum();          // still the sum of the values
```

`opposite` compares the numbers of successes when both sides have a threshold, and the totals otherwise.

### Counts by value

`countsByValue()` counts the dice by their kind and value. The outer key is the kind of the die (`CommonDice`, which holds the pips), the inner key is a value. For every kind each value from 1 up to its pips is a key, also with a count of zero. Dice of different kinds are never counted together. Both maps are unmodifiable and sorted.

```java
// 6d6 rolled 2, 4, 5, 5, 1, 6
Map<CommonDice, Map<Integer, Integer>> counts = result.countsByValue();
// {CommonDice[pips=6]={1=1, 2=1, 3=0, 4=1, 5=2, 6=1}}
```

With a threshold the value is the one after the modifier, so the keys of a kind go up to its highest value if it is above the pips.

### Natural roll

`natural()` has the shape of `countsByValue()`, but counts the values which were drawn, before the modifiers (`DieResult.rolled()`). The dice of explosions are counted too. The keys of a kind always go from 1 to its pips.

```java
// 2d6 + 2 with the threshold 4+, drawn 1 and 6: the values are 3 and 8
RollResult result = redicer.bucket().dice("2d6").cons(2).threshold("4+").roll().get();

result.natural();       // {CommonDice[pips=6]={1=1, 2=0, 3=0, 4=0, 5=0, 6=1}}
result.countsByValue(); // {CommonDice[pips=6]={1=0, 2=0, 3=1, 4=0, 5=0, 6=0, 7=0, 8=1}}
```

Without a threshold the modifiers are not a part of any die, so `natural()` and `countsByValue()` are equal.

### Critical hit and miss

A critical is decided by the natural value (`DieResult.rolled()`), before the modifiers. It has to be declared; without a declaration nothing changes.

```java
redicer.bucket().dice("d20").critical();           // miss on 1, hit on the pips (20)
redicer.bucket().dice("d20").criticalHitOn(19);    // hit on 19 and more; no misses
redicer.bucket().dice("d20").criticalMissOn(2);    // miss on 2 and less; no hits
redicer.bucket().dice("d20").critical().criticalHitOn(19); // both sides, hit from 19
```

`critical()` declares both sides with the default range, `criticalHitOn(n)` and `criticalMissOn(n)` declare one side each. The ranges must not overlap: `criticalMissOn(5).criticalHitOn(4)` throws `IllegalArgumentException`. An explicit value needs dice of one kind (and a value up to its pips), otherwise `IllegalArgumentException`; `critical()` works with any dice. A die with one pip has no default critical hit.

```java
// d20 - 15 with the threshold 10+, drawn 20: the value is 5
RollResult result = redicer.bucket().dice("d20").cons(-15).threshold(10).critical().roll().get();

result.criticalHits();  // the die with the natural 20
result.successCount();  // 1, a critical hit is a success whatever the value
```

`criticalHits()` and `criticalMisses()` do not need a threshold; without one the criticals are only reported and `sum()` does not change. With a threshold a critical hit is a success and a critical miss is a failure, whatever the value and the threshold, so `successCount()`, `successes()`, `failures()` and the opposite rolls follow. The dice of explosions can be critical. The second roll of a cascade has no criticals.

### Bucket inside a bucket

`Bucket.bucket(Bucket)` inserts a ready bucket. The outer bucket still makes one roll, and the result has one part for every inserted bucket. An inserted bucket is independent: it keeps its own dice, modifiers, threshold, criticals and provider, so one roll can cover two weapons with different statistics.

```java
Bucket sword = redicer.bucket().dice("2d6").cons(2).threshold(5);
Bucket dagger = redicer.bucket().dice("d4").critical();

RollResult result = redicer.bucket().bucket(sword).bucket(dagger).roll().get();

result.parts();        // the results of sword and dagger
result.sum();          // the sum of both parts
result.successCount(); // the successes of the parts which have a threshold (the sword)
```

`cons()`, `threshold()` and `critical()` of the outer bucket touch only its own dice (`dices()`, `constantPart()` and `threshold()` of the result are the own ones). `sum()`, `successes()`, `failures()`, `successCount()`, `criticalHits()`, `criticalMisses()`, `countsByValue()`, `natural()` and `truncated()` cover the own dice and the parts; a part without a threshold gives no successes and no failures, and `successCount()` throws `IllegalStateException` if neither the roll nor any part has a threshold (`hasThreshold()`). An error of an inserted bucket is returned by the roll of the outer one. `cascade()` of a bucket with inserted buckets throws `IllegalStateException`; `against()` compares the aggregated results. There is no text syntax.

### Try

`Bucket.tryRoll()` gives the same result as `roll()` as a vavr `Try`. The error of a roll is the cause, wrapped in `RollException`:

```java
String text = redicer.bucket().dice("2d6").tryRoll()
                     .map(RollResult::sum)
                     .map(String::valueOf)
                     .getOrElse("no result");

Try<RollResult> failed = redicer.bucket().dice("2d6 +").tryRoll();
failed.getCause(); // RollException, error() is the RollError
```

### Opposite rolls

Two sides roll against each other, for example an attack against a defence. The first one is blue, the second one is red; the higher total wins and equal totals are a draw.

```java
Bucket attack = redicer.bucket().dice("2d6").cons(2);
Either<RollError, OppositeRollResult> fight = redicer.opposite("2d6 + 2", "d20");
Bucket defence = redicer.bucket().dice("d20");
Either<RollError, OppositeRollResult> sameFight = attack.against(defence);
Either<RollError, OppositeRollResult> readyFight = redicer.opposite(attack, defence);

OppositeRollResult.Status status = fight.get().status(); // BLUE_WINS, RED_WINS or DRAW
RollResult blue = fight.get().blue();
```

If both sides roll with a threshold, `status()` compares the numbers of successes and `margin()` cancels them against each other: every success of one side removes one success of the other, and the winner keeps the difference.

```java
var fight = redicer.opposite("5d6 4+", "3d6 4+").get();
// blue: 4 successes, red: 3 successes

fight.status(); // BLUE_WINS
fight.margin(); // 1; 0 for a draw
```

Without a threshold on both sides `margin()` is the difference of the totals, the same measure as `status()`, so `margin()` is 0 exactly when the result is a draw. It throws `ArithmeticException` only if that difference does not fit in an `int`.

If one description is invalid, the result is its error. If both are invalid, the result is `RollError.Combined` with both errors.

### Exploding dice

A die marked with `!` is rolled again when it gives its highest value, and the new value is a new die in the result, after the die which exploded. This repeats until a roll is lower. `!5+` explodes on 5 or more (the drawn value, before the modifiers). Only the marked dice explode.

```java
RollResult result = redicer.roll("2d6! + 1d4").roll().get();
// the same for a bucket: redicer.bucket().exploding(2, Dices.D6).dice("d4")
// with a minimum: "2d6!5+" or exploding(2, Dices.D6, 5)

result.dices();     // every die, the exploded ones too
result.truncated(); // true if a chain was cut
```

One die explodes at most 3 times (`Redicer.DEFAULT_MAX_EXPLOSIONS`). Change it with `Redicer.withRandomProvider(provider).maxExplosions(10).build()`; the limit is used by `roll`, `bucket` and `opposite`. A longer chain is cut without an error and `truncated()` is `true`. The dice of a cascade roll do not explode again in the second roll.

### Cascade rolls

A cascade roll is defined by a bucket with a threshold. The bucket is rolled, and every die which reached the threshold is rolled again, each as a die of its own kind. `bucket.cascade()` throws `IllegalStateException` if the bucket has no threshold.

```java
var cascade = redicer.bucket().dice("3d6").cons(1).threshold("4+").cascade().cons(-2);

CascadeRollResult result = cascade.roll().get();

result.first();         // the first roll: 3, 2, 5 become 4, 3, 6; two successes
result.second();        // the second roll of 2d6: the dice are the successes
result.sum();           // the sum of the second roll
result.countsByValue(); // the dice of the second roll by value
```

The modifiers of the bucket do not move to the second roll. `cons` of the cascade changes the value of every die of the second roll, never below 1 (with `-2` above, a drawn 2 and 5 are 1 and 3). Without a success the second roll has no dice and `sum()` is 0. A cascade is reusable; every `roll()` rolls again.

## Build and benchmarks

The build needs JDK 25.

```bash
mvn verify                              # tests and quality checks
mvn javadoc:javadoc                     # the Javadoc has to pass without errors
mvn -P benchmarks test                  # JMH benchmarks from src/jmh/java, results in target/jmh/
```

The benchmarks (`pl.koziolekweb.redicer.benchmark`) cover:

| Class | What it measures |
| --- | --- |
| `DiceStringParserBenchmark` | the description parser: buckets, rolls with a threshold, single dice, thresholds |
| `BucketCreationBenchmark` | creating a bucket with the builder and with the parser, alone and with one roll; a single die from `Dice.of` and from `redicer.dice(...)` |
| `DiceRandomThroughputBenchmark`, `DiceRandomSharedBenchmark` | the generators behind `DiceRandom`: one thread, and four threads sharing one instance |
| `DiceRollBaselineBenchmark`, `RawRandomBaselineBenchmark` | a single d6 draw and the bare JDK generators, as a baseline |

Creating a bucket with the builder and with the parser costs about the same: from 130 ns to 280 ns for short descriptions (`2d6+2`, `2d6 + 1d4 - 1`, `2d6!5+ + d4`, `3d6+1 4+`) and about 6 µs for `1000d6`, with neither way always faster (3 shapes of 5 favour the parser). A single die takes 2 ns from `Dice.of` and 4 ns from `redicer.dice("d6")`. The numbers come from one machine with 3 forks; some rows are noisy, so run the benchmark yourself before you decide. Choose them with `-Djmh.include=<regular expression>` and the result file with `-Djmh.result=<path>`; `-Djmh.jvmArgs=<arguments>` adds JVM arguments to the forks and `-Djmh.quick=true` runs a short check without forks (the numbers are meaningless). A full run takes about 15 to 20 minutes.
