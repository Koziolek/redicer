# redicer

Dice library for java applications

## Trivia

When we developing game we need dices. In strategy games, RPGs, battle etc. we just need to throw 2d6+2 and check is troll dead. Redicer is small library that helps us to kill trolls.

## Usage

In Java it is easy:

```java
Redicer redicer = Redicer.build(); // defautl configuration

RollResult  resultMeta = redicer.roll("2d6 + 2");

int result = resultMeta.get();
int numberOfDices = resultMeta.dices().size();
int constanPart = resultMeta.constantPart();
```

### Custom generator

Redicer use `ThreadLocalRandom` to generate random numbers, but if you want you could use your own random generator. Just implement `RandomGenerator` interface and set it in configuration:

```java
Redicer redicer = Redicer
                        .withRandomGenerator(MyRandom::new)
                        .build(); // defautl configuration
```

### Predefined dices

In class `Dices` we have some predefined dices.

  - d2
  - d3
  - d4
  - d6
  - d8
  - d10 
  - d12
  - d20
  - d100

 All those dices could be buy in real world. Except d100 it is hard to throw. 

### Composing dices

There are two ways to make a `Roll`. First is just pass string into `redicer.roll` method. 

```java
RollResult  resultMeta = redicer.roll("2d6 + 2");
```

Second is to compose your bucket of dices:

```java
RollResult  resultMeta = Bucket
                            .dice("2d6")
                            .cons(2).roll();
```

Or

```java
RollResult  resultMeta = Bucket
                            .dice(2, Dices.D6)
                            .cons(2).roll();
```

## Will be in future

### Cascade rolls

### Oposite rolls
