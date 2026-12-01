# redicer

Dice library for java applications

## Trivia

When we developing game we need dices. In strategy games, RPGs, battle etc. we just need to throw 2d6+2 and check is troll dead. Redicer is small library that helps us to kill trolls.

## Requirements

Java 25.

## Usage

In Java it is easy:

```java
Redicer redicer = Redicer.build(); // default configuration

Either<RollError, RollResult> outcome = redicer.roll("2d6 + 2").roll();

RollResult resultMeta = outcome.get(); // throws if the outcome is an error

int result = resultMeta.get();
int numberOfDices = resultMeta.dices().size();
int constantPart = resultMeta.constantPart();
```

Every entry of `resultMeta.dices()` holds a die and the value drawn for it.

### Errors

A roll does not throw on a wrong description. It returns `Either` from [vavr](https://vavr.io) with a `RollError` on the left side:

  - `InvalidDescription` - the text could not be read; it knows the position of the problem,
  - `AlreadyRolled` - a `Roll` was used again,
  - `Overflow` - the result does not fit in an `int`.

```java
String text = redicer.roll("2d6 - d4")
                     .roll()
                     .fold(RollError::message, ok -> String.valueOf(ok.get()));
```

Wrong arguments in Java code, such as `Dice.of(0)`, throw `IllegalArgumentException`.

### Description syntax

  - dice are written as `2d6`; `k` may be used instead of `d` (`2k6`), case does not matter,
  - `d6` means one die,
  - terms are joined with `+` and `-`, in any order: `2d6 + 1d4 - 1`,
  - dice cannot be subtracted,
  - one description may contain at most 1000 dice.

### One-off roll

A `Roll` is a cup of dice thrown once. Ask `redicer` for a new one every time.

```java
Roll cup = redicer.roll(Dices.D20);

cup.roll(); // the result
cup.roll(); // RollError.AlreadyRolled
```

### Custom generator

Redicer uses `ThreadLocalRandom` to generate random numbers, but you could use your own generator. A `RandomProvider` returns a `DiceRandom`, whose `nextInt(min, max)` draws from the range including both `min` and `max`.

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

Other dice can be made with `Dice.of(7)` or read from text:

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

## Will be in future

### Cascade rolls

### Opposite rolls
