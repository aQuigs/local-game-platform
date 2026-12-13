package com.sqftware.gamenight.games.catchphrase

/** What there is to guess, written for this game: easy on the whole, and nothing that only its own parts would tell of. */
internal val WORDS: List<String> = listOf(THINGS, NATURE, DOINGS, PEOPLE_AND_PLACES, QUALITIES, PHRASES).flatMap { it.split(',') }.map { it.trim() }

private const val THINGS = """
accordion, alarm, almond, anchor, apron, armor, arrow, ashtray, avocado, backpack, bagel, balcony, balloon, bandage, banjo, barrel, basement, basket, bathtub,
battery, beard, bib, bicycle, biscuit, blanket, blender, blister, boomerang, bottle, bracelet, bread, brick, broccoli, broom, bruise, bubble, bucket, buffet,
button, cactus, cake, calculator, calendar, camera, candle, cannon, canoe, carpet, carrot, cash, casserole, catapult, ceiling, cello, cereal, chain, chalk,
champagne, chandelier, cheese, chess, chimney, chocolate, chopsticks, cigar, cinnamon, clock, coat, coconut, coffin, collar, comb, compass, confetti, cookie,
couch, coupon, cradle, crayon, crib, crown, crutches, cucumber, curtain, cushion, dagger, dessert, dial, diamond, diaper, dice, dictionary, diploma, doll,
donut, drawer, drum, dumpling, earring, elbow, elevator, engine, envelope, escalator, eyebrow, fence, ferry, fiddle, flag, flashlight, flute, fork, fossil,
fountain, freezer, fringe, funnel, garlic, gate, gift, glitter, glove, glue, goggles, gravy, guitar, hammer, hammock, handcuffs, handle, harp, hatchet,
helicopter, helmet, hinge, honey, hook, icicle, jacket, jar, jelly, jewelry, jigsaw, keyboard, kite, knapsack, knee, knife, knot, ladder, lampshade, lantern,
lasagna, laundry, lawnmower, leash, lemonade, lens, lettuce, lid, lipstick, luggage, macaroni, magnet, map, marshmallow, mask, mattress, meatball, medal,
microphone, microscope, mirror, mitten, mop, mousetrap, muffin, mustache, mustard, napkin, necklace, needle, newspaper, noodle, nostril, oar, olive, omelet,
onion, oven, oyster, padlock, pajamas, pancake, parachute, passport, pasta, peanut, pebble, pencil, perfume, piano, pickle, pillow, pinata, pipe, pizza,
plaid, plug, pocket, popcorn, postcard, pretzel, pudding, pumpkin, puppet, puzzle, quilt, radio, raisin, ransom, receipt, recipe, ribbon, robot, rocket, rope,
ruler, saddle, salad, sandal, sandwich, sauna, sausage, saxophone, scar, scarf, scissors, screwdriver, shampoo, shelf, shoelace, shovel, shower, siren,
skateboard, skeleton, skirt, sled, sleeve, slippers, sneaker, soap, sock, soup, spaghetti, spatula, sponge, spoon, stamp, stapler, statue, stethoscope, stool,
straw, submarine, suitcase, sunglasses, surfboard, sushi, sword, syrup, tablecloth, tambourine, taxi, teapot, telescope, tent, thermometer, thumb, ticket,
tissue, toaster, toilet, tongue, toothpaste, torch, towel, tractor, trampoline, treadmill, tricycle, trophy, trumpet, tuxedo, umbrella, uniform, vacuum, vase,
vest, violin, vitamin, waffle, wagon, wallet, wallpaper, wand, whistle, wig, windmill, wrench, wrinkle, xylophone, yogurt, zipper
"""

private const val NATURE = """
acorn, alligator, ant, avalanche, badger, bamboo, bat, beaver, beetle, blizzard, branch, breeze, butterfly, camel, canyon, caterpillar, cheetah, chicken, cloud,
cobra, comet, coral, cow, crab, cricket, crocodile, crow, daisy, desert, dinosaur, dolphin, donkey, dragonfly, duck, dust, eagle, earthquake, echo, eclipse,
elephant, feather, fire, flamingo, flea, flood, fog, forest, fox, frog, galaxy, giraffe, glacier, goat, goldfish, gorilla, gravity, hamster, hedgehog, horse,
hurricane, hyena, iceberg, island, jellyfish, jungle, kangaroo, kitten, koala, lava, lightning, lion, lizard, llama, lobster, maple, mole, moon, mosquito, moss,
mud, mushroom, octopus, ostrich, otter, owl, panda, parrot, peacock, pearl, penguin, petal, pig, pigeon, planet, poodle, porcupine, puddle, rabbit, raccoon,
rainbow, reindeer, river, rooster, rose, salmon, sand, scorpion, seagull, seaweed, shadow, shark, sheep, skunk, sloth, snail, snowflake, spider, squid,
squirrel, starfish, sunflower, sunset, swamp, swan, termite, thunder, tide, tiger, tornado, tortoise, tulip, turkey, vine, volcano, vulture, walrus, wasp,
waterfall, whale, wolf, worm, zebra
"""

private const val DOINGS = """
applaud, argue, babysit, bake, balance, bark, bet, blink, blush, boil, borrow, bounce, bow, brag, breathe, bribe, burp, camp, celebrate, chase, chew, chop, clap,
climb, confess, cough, crawl, cry, daydream, deliver, dig, dive, drip, drool, drown, eavesdrop, escape, exercise, explode, faint, fall, fidget, flirt, float,
fold, forget, forgive, frown, gamble, gargle, gasp, giggle, gossip, hatch, hibernate, hide, hiccup, hitchhike, howl, hug, hum, hunt, hypnotize, iron, itch,
jog, juggle, kidnap, kiss, knit, kneel, laugh, lean, lick, limp, listen, marry, melt, mumble, nap, nod, paint, panic, peel, pinch, poke, pout, pray, pretend,
quit, rescue, rhyme, ride, sail, scratch, shave, shiver, shout, shrug, sigh, skip, sleepwalk, slip, slurp, smuggle, snap, sneak, sneeze, sniff, snore, sob,
spit, squeeze, squint, stare, steal, sting, stretch, stumble, stutter, surrender, swallow, sweat, swim, tackle, tickle, tiptoe, toast, trip, vote, wander, wave,
whisper, wink, wrestle, yawn, yell, yodel
"""

private const val PEOPLE_AND_PLACES = """
accountant, acrobat, actor, airport, aquarium, Aladdin, astronaut, attic, aunt, Australia, author, baby, bakery, bank, barber, Batman, beach, beggar, bride,
bridge, burglar, butcher, butler, Canada, carpenter, casino, castle, cathedral, cave, cemetery, champion, Charlie Chaplin, chauffeur, church, Cinderella, circus,
Cleopatra, clown, coach, courtroom, cousin, cowboy, customer, dentist, detective, dragon, Dracula, dungeon, Egypt, Einstein, elf, farm, gardener, genie, ghost,
giant, grandmother, Greece, gym, Hawaii, Hollywood, hospital, hotel, housewarming, husband, igloo, Italy, jail, James Bond, Japan, judge, jury, kindergarten,
king, King Kong, kitchen, knight, landlord, Las Vegas, lawyer, library, lifeguard, lighthouse, London, magician, mailman, mayor, mechanic, mermaid, Mona Lisa,
monk, mummy, museum, neighbor, New York, nun, nurse, orchestra, orphan, Paris, passenger, Peter Pan, pharmacy, pilot, Pinocchio, pirate, playground, plumber,
president, princess, pyramid, referee, restaurant, roommate, sailor, Santa Claus, scientist, sheriff, Sherlock Holmes, sidekick, spy, stadium, supermarket,
surgeon, tailor, teenager, theater, thief, tourist, treehouse, twins, vampire, ventriloquist, waiter, werewolf, winery, witch, wizard, zombie, zoo
"""

private const val QUALITIES = """
allergy, anger, asleep, autumn, awkward, backwards, bald, bankrupt, barefoot, birthday, bitter, bored, brave, busy, chubby, clumsy, cold, concert, courage,
cozy, crooked, curly, dark, deadline, dirty, dizzy, drunk, dusty, electricity, embarrassed, empty, expensive, famous, fancy, fashion, fever, flat, fragile,
Friday, frozen, fuzzy, gold, greedy, guilty, hairy, Halloween, handsome, haunted, heavy, homesick, honeymoon, honest, hungry, insomnia, invisible, jealous,
language, late, lazy, left, lonely, loud, lucky, lullaby, luxury, magic, midnight, migraine, muscle, music, naked, narrow, nervous, nickname, nightmare, noisy,
odor, opera, parade, patient, picnic, poison, polite, popular, pregnant, proud, quiet, rotten, rude, rumor, rusty, salty, secret, selfish, sharp, shy, silence,
slippery, smell, smoky, sneaky, sour, spicy, sticky, stingy, stubborn, stupid, summer, surprise, tall, tax, tennis, thirsty, tiny, tired, toothache, traffic,
ugly, vacation, warm, wedding, weekend, wet, wrong, yellow, yoga
"""

private const val PHRASES = """
air guitar, all ears, baby shower, bachelor party, back seat driver, bad hair day, bear hug, bed of roses, beginner's luck, belly button, belly dancer,
best man, better half, big shot, birds and bees, birthday suit, black sheep, blind date, body language, booby trap, boy band, brain freeze, break a leg,
break the ice, bubble bath, bucket list, bumper cars, bungee jump, butter fingers, call it a day, car wash, cat nap, chain reaction, chicken out, chill pill,
close call, cloud nine, cold feet, cold shoulder, comic book, copycat, corner office, cotton candy, couch potato, crash diet, credit card, cry wolf,
crystal ball, cup of tea, dead end, deep breath, dinner party, double chin, down to earth, dress rehearsal, drive through, early bird, evil twin, eye contact,
fairy tale, family reunion, fast food, Ferris wheel, finish line, first aid kit, first kiss, fish out of water, flea market, fortune cookie, four leaf clover,
freckles, french fries, full moon, garage sale, gift wrap, goose bumps, gold digger, grand piano, green thumb, guard dog,
guilty pleasure, gut feeling, guinea pig, hair dryer, half asleep, happy hour, head over heels, heart attack, hide and seek, high five, high heels, hit the road,
hit the sack, hold your horses, hot air balloon, hot potato, hot tub, house of cards, ice breaker, ice skates, identity theft, in the dark, inside joke,
jet lag, joy ride, jump rope, junk mail, keep a secret, kick the bucket, knock on wood, last call, last minute, leap year, let it go, lie detector,
life of the party, lip sync, long shot, lost and found, love letter, love triangle, lunch break, make a wish, make up your mind, midlife crisis, mind reader,
mint condition, mother in law, movie star, music box, night owl, nose job, off the hook, old flame, on the fence, one night stand,
open bar, out of the blue, pain in the neck, panic button, parking ticket, party animal, pen pal, personal trainer, photo finish, pie in the face,
piece of cake, piggy bank, piggyback ride, pinky swear, play dead, poker face, pop the question, pool party, pot of gold, power nap, practical joke, pull strings,
puppy love, quicksand, rain check, read my lips, red carpet, red handed, road rage, road trip, rock bottom, roller coaster, room service, rubber duck,
running late, rush hour, safety pin, scavenger hunt, second chance, second hand, secret admirer, see eye to eye, set in stone, shooting star, short fuse,
sick day, silent treatment, sixth sense, skinny dip, sleeping bag, sleeping beauty, slow motion, small talk, smoke signal, snowball fight, speed bump,
spill the beans, spring cleaning, square dance, stage fright, stand up comedy, staring contest, steal the show, stomach ache, street smart, sugar rush,
Sunday driver, sweet tooth, table manners, take a hike, talk show, tea party, teacher's pet, text message, third wheel, thumb war, tie the knot, time machine,
tip jar, tongue twister, tooth fairy, top secret, traffic jam, treasure chest, trick or treat, true love, tug of war, two left feet, under the weather,
up in the air, video game, wake up call, walk the plank, water balloon, white lie, wild goose chase, window shopping, wishful thinking, wishing well, yard sale
"""
