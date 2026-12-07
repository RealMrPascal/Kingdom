# Changelog
## [1.8.5 (MONTH xth, 2026)](#1-8-5)
## [1.x.x (MONTH Xth, 2026)](#1-x-x)

### Changes
- Pokémon learnsets have been updated to include the additional contexts up to Champions, and existing learnsets have been tweaked to apply past-gen level-up moves more generously for TM unlocks.

### Fixes
- Fixed Ampharos' eyes not emitting particles
- Fixed Alolan Raticate's cry not playing
- Fixed Spinda's level up learnset from BDSP data mixups
- Removed Freeze-Dry from Darmanitan-Zen

### TEST
### Pokémon Added
#### Generation 4
- Snover
- Abomasnow

#### Generation 7
- Grubbin
- Charjabug
- Vikavolt

#### Generation 9
- Greavard
- Houndstone

## [1.8.0 (MONTH Xth, 2026)](#1-8-0)

### Additions
- You can now view the biome, level, and date you caught a Pokémon.
- Added the `healersSetSpawn` gamerule. When enabled, using a healing machine will set your spawnpoint.
- A Pokémon holding a Power item now gains 1 point in the corresponding riding stat every two minutes while being ridden. The interval is configurable, and can be disabled with `-1`.
- Added sounds to Play rough, Gigaton Hammer and Pyro Ball
- Certain Pokémon now have custom, animation-driven footstep sounds that change based on the surface! We're slowly working on adding them to all animated Pokémon, but for now we've covered most that are rideable on land.
  - Added footstep sounds to Charizard, Venusaur, Blastoise, Parasect, Arcanine, Dewgong, Rhydon, Rhyhorn, Parasect, Mr. Mime, Lapras, Aerodactyl, Dragonite, Ariados, Girafarig, Heracross, Ursaring, Mantine, Skarmory, Slaking, Camerupt, Flygon, Altaria, Tropius, Salamence, Metagross, Staraptor, Bastiodon, Honchkrow, Garchomp, Lickilicky, Mamoswine, Zebstrika, Darmanitan, Crustle, Archeops, Golurk, Bouffalant, Braviary, Hisuian Braviary, Skiddo, Gogoat, Tyrantrum, Goodra, Hisuian Goodra, Noivern, Vikavolt, Mudsdale, Corviknight, Duraludon, Wyrdeer, Ursaluna, Sneasler, Kilowattrel, Espathra, Cyclizar, Farigiraf and Archaludon.
- Unremarkable and Masterpiece Teacups now have new sounds

### Model updates for the following Pokémon
- Cramorant
- Surskit
- Masquerain
- Karrablast (texture update)
- Zoroark (texture update)
- Blaziken (fire emissives)
- Vaporeon (bone adjustment)
- Galarian Yamask (small change in stone height)
- Runerigus (eye adjustment)
- Togedemaru (eye locators)
- Minior (eye locators)
- Foongus (bone rearrangement)
- Marill (toe adjustment)


### Animation updates for the following Pokémon
- Trapinch
- Vibrava
- Eevee
- Vaporeon
- Flareon
- Cramorant
- Dreepy
- Drakloak
- Galarian Yamask
- Runerigus
- Noibat
- Dusk Lycanroc
- Caterpie
- Amoonguss
- Azumarill
- Electrode
- Wurmple
- Karrablast
- Zorua
- Zoroark

### Changes
- Amethyst now grows from Typegem core blocks like typegems do
- Updated the recipe category for the Create compatibility EXP Candy recipe
- Added No Man's Lands' Honeyed Apple to the Leaves Leftovers tag
- Updated Unown's punctuation form names from `!` and `?` to `Exclamation` and `Question`, changing their visible form labels in tooltips and mod integrations.
- Pokémon that received footstep sounds this update no longer make the usual Minecraft footstep sounds. Footstep sounds have also been removed for Crobat. (Note, game event detection like with Sculk Sensors still functions as normal.)
- Pokémon that received footstep sounds this update no longer make the usual Minecraft footstep sounds. (Note, game event detection like with Sculk Sensors still functions as normal.)
  - Footstep sounds have also been removed for Gastly, Magnemite, Magneton, Magnezone, Crobat, Hydreigon, Volcarona, Dhelmise and Dragapult.
- Skiddo no longer unintentionally plays its cry sound during its status animation.

### Fixes
- Fixed Ponigiri food values for AppleSkin integration
- Fixed errors emitted by typos in Parched Peat bog structure files
- Fixed Unown punctuation forms (? and !) resolving to duplicate Showdown IDs and colliding in form displays.
- Removed unimplemented Sweet Heart recipe 
- Fixed a 1.5-second visual delay in damage and fainting animations when combining Pledge moves in double battles.
- Fixed flying mounts taking off after a single jump press on NeoForge instead of a double press
- Avoid updating helditem representations if nothing has actually changed

### Developer
- Fixed JsonArray to MoValue conversion not working properly. 

### Molang & Datapacks
- `q.is_standing_on_blocks` now properly checks for non-full blocks like slabs, Mud or Soul Sand.
- Added Molang functions to play footstep sounds based on the corresponding surface. These are intended to be used by Pokémon animations.
- Pokémon can now have their Minecraft footstep sounds silenced in their poser. This doesn't affect emitting game events.
- Fixed the Molang coalescing operator not working the way you'd expect a coalesce operator to. 
- Added `v.spawnable_position` to the weight spawn rule component's "weight" expression
- Pokémon can now have their Minecraft footstep sounds silenced in their species file. This doesn't affect emitting game events.

### Particles
#### New Move Animations
- Acrobatics
- Air Cutter
- Air Slash
- Baby-Doll Eyes
- Dual Wingbeat
- Electro Ball
- Facade
- Fake Out 
- Feather Dance 
- Focus Energy 
- Follow Me 
- Foresight 
- Fury Attack 
- Fury Swipes 
- Heat Wave 
- Hone Claws 
- Mean Look
- Metronome
- Overheat
- Peck
- Pin Missile
- Pluck
- Poison Sting
- Rapid Spin
- Roar
- Sketch
- Tailwind
- Twineedle
- Whirlwind
- Wing Attack

#### Updated Move Animations
- Egg Bomb
- Leer
- Water Shuriken

### Localization
- Updated translations for:
