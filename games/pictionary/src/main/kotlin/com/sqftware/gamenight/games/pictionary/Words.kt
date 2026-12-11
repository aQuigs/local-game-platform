package com.sqftware.gamenight.games.pictionary

import com.sqftware.gamenight.table.Dye

/** What a word is of, as a square of the board and a line of a card are marked for it. */
enum class Category(val mark: String, val color: Dye, val called: String, words: String) {
    PERSON_PLACE_ANIMAL("P", Dye.YELLOW, "Person, place or animal", PEOPLE_PLACES_ANIMALS),
    OBJECT("O", Dye.BLUE, "Object", OBJECTS),
    ACTION("A", Dye.ORANGE, "Action", ACTIONS),
    DIFFICULT("D", Dye.GREEN, "Difficult", DIFFICULT_WORDS),
    ALL_PLAY("AP", Dye.RED, "All Play", FOR_EVERYONE),
    ;

    val words: List<String> = words.split(',').map { it.trim() }
}

// Written for this game. Only letters and single spaces, so that any of them can be typed
private const val PEOPLE_PLACES_ANIMALS = """
airport, alligator, angel, ant, artist, astronaut, baby, baker, ballerina, barn, bat, beach, bear, beaver, bee, bride, bridge, bull, butcher,
butterfly, camel, campground, castle, caterpillar, cave, cheerleader, chef, chicken, church, circus, city, classroom, clown, cow, cowboy, crab,
dentist, desert, detective, diver, doctor, dolphin, dragon, duck, eagle, elephant, Egypt, farmer, firefighter, fisherman, flamingo, forest, fox, frog,
gas station, genie, ghost, giraffe, goat, goldfish, golfer, gorilla, grandmother, gym, hairdresser, hedgehog, hippo, horse, hospital, hotel, igloo,
island, jail, jellyfish, judge, jungle, kangaroo, king, kitchen, knight, ladybug, library, lifeguard, lion, lobster, magician, mailman, mermaid,
monkey, moose, mosquito, mouse, mummy, museum, North Pole, nurse, octopus, orchestra, ostrich, owl, painter, panda, Paris, parrot, peacock, penguin,
photographer, pig, pilot, pirate, planet, playground, plumber, polar bear, porcupine, prison, pyramid, queen, rabbit, referee, reindeer, restaurant, robot,
rooster, sailor, scarecrow, scorpion, seal, shark, sheep, skunk, sloth, snail, snake, snowman, spider, spy, squirrel, stadium, starfish, surfer, swan, teacher,
theater, thief, tiger, tourist, turkey, turtle, twins, unicorn, vampire, vet, volcano, waiter, walrus, waterfall, whale, witch, wizard, wolf, worm, zebra, zoo
"""

private const val OBJECTS = """
accordion, anchor, apple, arrow, axe, backpack, bagel, balloon, banana, bandage, barbecue, basket, bathtub, battery, bed, bell, belt, bench, bicycle,
binoculars, birdcage, blender, book, boomerang, boot, bottle, bow tie, bowl, box, broom, bucket, bus, cactus, cake, calculator, camera, candle, cannon, canoe,
carrot, castanets, chain, chair, cheese, chess set, chimney, clock, coat hanger, compass, corn, couch, crayon, crown, cup, curtains, diaper, dice, donut, door, drill,
drum, dustpan, earring, egg, envelope, eraser, fan, faucet, fence, fishing rod, flag, flashlight, flip flops, flute, fork, fountain, french fries, frying pan, garbage can,
glasses, glove, grapes, guitar, hairbrush, hamburger, hammer, hammock, harp, helicopter, helmet, hot dog, hourglass, ice cream cone, iron, jar, kettle, key, kite, knife,
ladder, lamp, lawn mower, light bulb, lighthouse, lipstick, magnet, mailbox, map, match, microphone, microscope, mirror, mitten, mop, motorcycle, mousetrap, mushroom, necklace,
needle, paintbrush, paper clip, parachute, pencil, piano, pillow, pineapple, pizza, popcorn, rake, refrigerator, ring, rocket, rocking chair, roller skate, rope, ruler, sailboat,
sandwich, saw, scarf, scissors, screwdriver, shovel, shower, skateboard, sled, slide, sock, spoon, stairs, stapler, stethoscope, stove, submarine, suitcase, sunglasses, sword, taco,
teapot, telescope, tent, toaster, toilet, toothbrush, tractor, traffic light, train, trampoline, treasure chest, trophy, trumpet, umbrella, vacuum cleaner, vase, violin, wallet, wheelbarrow,
whistle, windmill, wine glass, yo yo, zipper
"""

private const val ACTIONS = """
applaud, argue, arrest, bake, bark, beg, bite, blink, blow bubbles, blush, bounce, bow, bowl, box, break, brush your teeth, build, burp, bury, carry, catch, chase, chew, chop, clap,
climb, comb, cook, cough, crash, crawl, cry, cut, dance, dig, dive, dream, dress, drink, drip, drive, drop, drown, dust, eat, erase, explode, faint, fall, feed, fight, fish, float,
fly, fold, frown, giggle, golf, hang, hatch, hide, hitchhike, hop, hug, hunt, ice skate, itch, jog, juggle, jump, jump rope, kick, kiss, knit, knock, laugh, leak, lick, lift, limp, listen,
march, marry, measure, melt, milk a cow, mow, nap, open, pack, paint, parachute, pay, peel, photograph, pinch, plant, point, pour, pray, propose, pull, punch, push, rain, rake, read, rescue,
ride, roast, row, run, sail, salute, scratch, scream, sew, shave, shiver, shoot, shop, shout, shower, shrug, sing, sink, sit, ski, sleep, sleepwalk, slip, smell, smile, snap, sneeze, snore, snorkel,
spill, spin, splash, squeeze, stab, stretch, sunbathe, surf, swallow, sweat, sweep, swim, swing, talk, teach, tear, throw, tickle, tie, tiptoe, trip, vote, vomit, wake up, walk the dog, wash, water, wave,
weigh, whisper, whistle, wink, wrap, wrestle, write, yawn, yell
"""

private const val DIFFICULT_WORDS = """
advice, afternoon, allergy, anniversary, appetite, atmosphere, autumn, bacteria, bankrupt, bargain, birthday, blackout, boredom, brainstorm, bruise, calorie, century, champion, chaos, childhood, climate,
coincidence, comfort, competition, courage, crime, crowd, curfew, danger, deadline, debt, democracy, diet, disaster, discount, distance, divorce, dizzy, doubt, drought, echo, economy, electricity, emergency,
energy, envy, evolution, exam, exercise, expensive, fame, fashion, fear, flavor, fragile, freedom, friendship, fuel, funeral, future, garlic breath, generation, genius, gossip, gravity, greed, guilt, habit,
half, hangover, harvest, headache, heaven, history, holiday, homesick, honesty, hope, hunger, hurricane, illusion, imagination, inflation, injury, insomnia, insurance, internet, invisible, jealous, jet lag, justice, karma,
kingdom, language, law, leftovers, leap year, level, lie, loneliness, loud, luck, luxury, magic, marriage, medicine, memory, midnight, miracle, money, music, mystery, neighbor, nightmare, noise, nothing, nutrition, opposite,
orbit, oxygen, pain, parallel, password, patience, peace, pollution, poison, population, poverty, pressure, privacy, profit, promise, protest, quarantine, rainy season, recipe, recycle, reflection, religion, retirement, reunion,
revenge, rhythm, rumor, rush hour, safety, scent, secret, shadow, shelter, shy, silence, sixth sense, skeleton key, soul, speed limit, stain, strategy, stress, success, sunburn, surprise, tax, team, technology, temperature, tension,
thirst, time travel, tomorrow, traffic jam, tradition, trust, truth, vacation, vegetarian, victory, virus, vision, volume, wealth, weather, weekend, whirlpool, wisdom, world record, yesterday, youth, zero
"""

private const val FOR_EVERYONE = """
alarm clock, apple pie, baby shower, back flip, bad breath, bald, banana split, baseball, basketball, beard, bedtime, birthday cake, blizzard, bookworm, bowling, breakfast in bed, bunk bed, campfire, car wash, cartoon, cat food,
chewing gum, chopsticks, cobweb, cold, comet, cookie jar, couch potato, crossword, crosswalk, cruise ship, daydream, diamond ring, dog house, dinner, earthquake, elevator, escalator, eyebrow, family tree, ferris wheel, finger painting,
fireplace, fireworks, first aid, flat tire, flood, flower bed, football, footprint, full moon, garage sale, gingerbread house, goosebumps, gold mine, grass stain, hair dryer, haircut, hammerhead, handcuffs, handshake, haunted house, heart,
hiccups, high five, high heels, hot air balloon, hopscotch, ice cube, jack in the box, jigsaw puzzle, karate, ketchup, lemonade stand, life jacket, lightning, limbo, log cabin, lost, love letter, lullaby, merry go round, message in a bottle,
mountain, movie, muscle, newspaper, night light, nest, nosebleed, ocean, one way street, pancakes, parade, parking lot, piggy bank, picnic, pillow fight, pinata, playing cards, ponytail, pop quiz, puddle, quicksand, rainbow, remote control, road trip,
roller coaster, sandcastle, school bus, seat belt, seesaw, selfie, shooting star, shopping cart, sleeping bag, slow, snow globe, snowball fight, soap, solar system, spaghetti, speed bump, spring, stop sign, sunrise, surprise party, swimming pool,
tail, tattoo, tea party, tennis, thumb, tic tac toe, toe, tooth fairy, tornado, totem pole, toy, traffic cop, treehouse, tug of war, tunnel, valentine, video game, wedding cake, wet paint, wheelchair, wind, wishing well, yard, yoga
"""
