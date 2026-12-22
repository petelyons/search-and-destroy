# Search and Destroy - Game Rules and Development Guide

# Style
- Be concise. Minimize explanations unless asked.
- Just make the changes — don't narrate what you're doing or why unless it's non-obvious.
- Skip summaries of what you changed after edits.
- 

## Overview

A hex-grid, turn-based strategy game. Players start with one city and one infantry unit. They must explore the map, capture cities, produce units, and destroy all enemies to win.

## Map

- Hex grid with two terrain types: **land** and **water**
- Land is grouped into **continents** (computed by flood-fill at board creation)
- Cities are always on land tiles
- Players start at coastal cities on different continents (`CityManager.assignCities`; falls back to any coastal city if the map has too few continents)

### Generated maps

- New Game generates a fresh map (`mapgen.MapGenerator.generate(MapSize)`): Small 25×25, Medium 50×50 (default), Large 75×75, X-Large 100×100. At launch a splash screen (`fx.SplashScreen`) offers New Game (the same dialog as File > New: players and map size) or Load Saved Game; no map is generated until one is chosen
- Continents come in fixed size classes (`mapgen.ContinentClass`, taken from MedMap): Large 110–140, Medium 60–100, Small 25–45 hexes, plus islets of 1–6, drawn in MedMap's mix (4:3:5, plus 3 islets). The classes are the same on every map size, so bigger maps get more continents, not bigger ones; land is 30–40% of the map
- Land may touch edges and corners. Continents stay at least one water hex apart, and all water is one connected ocean with no lakes (growth never takes a hex that would split the ocean)
- Cities are placed by `mapgen.CityPlacer` on every map: one per 18 land hexes (MedMap's density), at least 3 hexes apart, shared by continent area. Every continent of 25+ hexes gets at least one city and its first city is a port; 45% of all cities are ports on every map size
- All randomness goes through `RandomUtil`, so a seed reproduces a map
- The hand-made maps (`MedMap.sdm`, `BorderLand.sdm`, `SampleMap.sdm`) are kept for the headless AI tools (`AITestCLI`) and tests

## Victory and Defeat

A player loses when they have no cities AND no land units that could capture a city. The remaining player wins.

## Stacking Rules

**1 unit per hex**, with three exceptions:
1. **Cities** - units can stack freely in a city
2. **Transports/Carriers** - carried units stack up to carry capacity
3. **Air units** - can end their turn on the same hex as one friendly land or sea unit

Use `Game.canPlaceUnit(unit, location)` for all stacking checks.

## Units

### Unit Stats Table

| Type | Travel | Moves | Hits | Attack | Cost | Fuel | Vision | VDist | Weight |
|------|--------|-------|------|--------|------|------|--------|-------|--------|
| Infantry | LAND | 1 | 2 | 1 | 5 | - | SURFACE | 1 | 1 |
| Armor | LAND | 2 | 4 | 2 | 10 | - | SURFACE | 1 | 2 |
| Fighter | AIR | 5 | 2 | 1 | 10 | 20 | SURFACE | 3 | 1 |
| Bomber | AIR | 4 | 2 | 3 | 15 | 32 | SURFACE | 3 | 0 |
| Cargo Plane | AIR | 3 | 2 | 0 | 15 | 18 | SURFACE | 5 | 0 |
| Destroyer | SEA | 3 | 3 | 3 | 20 | - | COMPLETE | 2 | 0 |
| Transport | SEA | 2 | 2 | 0 | 30 | - | SURFACE | 1 | 0 |
| Submarine | SEA | 2 | 4 | 4 | 30 | WATER | 2 | 0 |
| Cruiser | SEA | 2 | 8 | 3 | 40 | - | COMPLETE | 3 | 0 |
| Carrier | SEA | 2 | 6 | 1 | 50 | - | SURFACE | 2 | 0 |
| Battleship | SEA | 2 | 12 | 4 | 50 | - | SURFACE | 2 | 0 |

- **Moves** = hexes per turn (`dist`)
- **Fuel** = `maxFuelMultiplier * dist` (-1 means unlimited). Air units die when fuel runs out.
- **Cost** = production turns in a city
- **Weight** = space consumed when carried (Infantry=1, Armor=2)

### Carrying

| Carrier Type | Capacity | Carries |
|-------------|----------|---------|
| Transport | 6 | Infantry, Armor |
| Cargo Plane | 1 | Infantry (only loads in owned cities) |
| Aircraft Carrier | 6 | Fighter |

### Movement Rules

- **LAND** units can only move on land hexes
- **SEA** units can only move on water hexes (and into cities)
- **AIR** units can move on any hex. They consume fuel every move and must land in a friendly city or on a carrier before fuel runs out or they die.
- Air range (`AirRange.reach`): each hex burns one fuel except a step into a city; a carrier refuels a plane that lands on it, so its last step may use the last fuel. The drag arrow is amber past half the fuel left (unless landing in an own city or carrier) and red where the plane would crash; a red drag is refused unless no own city or carrier is in range (the plane is lost anyway, so it may still move or attack). City air paths and group moves skip planes that can't reach.
- **AIR** units refuel when they land in an own city or on a carrier, and each turn they start there
- Moving into your own city ends your turn and triggers repair (+1 hit) and refuel
- Paths never pass through a city that isn't the mover's own (entering one is an attack or refused); such a city can only be the destination
- Units block a path only within the mover's reach this turn (`PathFinder`: moves left + 1 hexes); farther ones are ignored since they'll likely have moved, so an order to a spot hemmed in far away is kept. If units within reach leave no way through, the move is cancelled and the unit keeps its remaining moves for the player
- A unit's moves reset each turn via `Life.resetForTurn()`

## Transport Loading and Unloading

Transports and Cargo aircraft are the only way to move infantry and armor across the sea. This is fundamental to gameplay.

### Transport States

A transport has three states: **loading**, **unloading**, and **normal**.

- **Loading** = Sentry mode in a city or on the coast. `autoLoad()` picks up compatible units. A transport cannot move while in loading state.
- **Unloading** = `unloadingMode` is true. Set when the Unload order executes. A transport can still move while unloading.
- **Normal** = neither loading nor unloading.

### unloadingMode Lifecycle

- Set to `true` when the Unload order executes
- Persists across turns
- Cleared when the transport moves away from coast (no adjacent land hexes; cargo goes back to sentry) OR when the cargo list becomes empty (`removeCarried()`)
- Cleared when a human player gives the transport a Sentry order (`AssignOrderCommand` → `Unit.cancelUnloading()`); woken cargo goes back to sentry.

### Loading Flow

1. **Auto-load at cities** (`Unit.autoLoad()`) - transports/carriers in sentry at a city automatically pick up compatible units that are idle (no orders, sentry, or skip turn); each unit goes on the fullest loading carrier there with room (`Unit.fullestLoaderFor`), so one fills before the next. Land units moving onto a hex with transports also board the fullest one
2. **Auto-load on movement** (`Unit.move()`) - land units moving onto a hex with a friendly transport auto-load; fighters auto-load onto carriers
3. **Movement resolver** (`MovementResolver.resolveLoad()`) - land units trying to move to water with a transport there get loaded

### Unloading Flow

- **AI players**: `Unit.unload()` bulk-moves all carried units to adjacent valid hexes
- **Human players**: `wakeDisembarkableUnits()` wakes carried units one at a time. The player is prompted to move each unit individually (or sentry it to stay aboard).
- A carried unit is only woken if `canDisembark()` returns true — there must be at least one adjacent hex that is travelable for that unit type AND passes `canPlaceUnit()` stacking rules.
- Wake checks happen at: start of turn (`beginTurn()`), when the Unload order executes, and once the transport's turn is over if it moved along the coast while unloading (not after each step)
- Cargo plays before its transport: `Player.unplayedUnits()` holds the transport back while any cargo still awaits a disembark decision, and lists cargo longest move range first (armor before infantry)
- Skipping a carried unit skips only that unit. Once the transport's turn is over and the rest of its cargo has played, skipped cargo with moves left gets one more chance if the transport is still unloading (`UnitTurnState.offerSecondChance`)

## Combat

### Unit vs Unit
- Attacker and defender trade blows (50% hit chance per round for each)
- Damage = `ceil(baseAttack * effectivenessMultiplier)` from `UnitMatchups`
- Continues until one unit dies (hits reach 0)
- Loser is killed; winner survives with remaining hits

### City Capture
- Only **land units** can capture cities
- The attacking unit is always consumed on capture (win or lose)
- **Unowned city**: 50% capture chance
- **Enemy city**: attacker fights all land defenders in sequence, then 50% capture. Non-land defenders have a 25% chance of being killed as collateral.
- **Bombers** can attack enemy cities (sets back production) but cannot capture

### Bombardment
- Battleships and cruisers only (unit menu Bombard..., `AttackMode`), against an enemy land unit the player can see
- One-way attack, no return fire
- Multiple shots with 50% hit chance each
- `orders.Attack`: a target farther than one hex is approached first (stopping short of enemies, keeping the order across turns); it fires once adjacent with moves left and uses the rest of the turn

## Cities

- Cities produce one unit type at a time, taking `Type.getCost()` turns
- Cities have **edicts** (standing orders): auto-route units, air patrol, auto-sentry
- While picking a city path, the arrow shows the path's length in hexes (`Game.travelDistance`, units ignored; air is straight-line)
- **Air Patrol** (`edicts.AirPatrol`): keeps up to 2 of the city's idle fighters/bombers on patrol loops (city → two waypoints → city) planned by `AirPatrolRoute`: waypoints over water, the loop fits one tank, the second loop keeps away from the first. Planes out on the loop or stopped to report count toward the 2 (the `Patrol` remembers its `homeCity`). Unchecking it sends the planes home (sentry if already in the city)
- Cities repair (+1 hit) and refuel units that enter them
- `bombCity()` resets production progress

## Vision

Four levels: `NONE`, `SURFACE` (sees everything except subs), `WATER` (sees only naval), `COMPLETE` (sees everything).

- Visibility recalculated every turn: cleared, then rebuilt from all owned units and cities
- Cities provide COMPLETE vision at distance 3
- Each unit type has a visionDistance and Vision type (see stats table)
- Submarines are only visible to COMPLETE or WATER vision

## Orders

Orders are the game-logic layer for unit behavior. Key order types:

| OrderType | Behavior |
|-----------|----------|
| MOVE | Pathfind to destination, one step per move point |
| EXPLORE | Find nearest unexplored frontier, move toward it |
| SENTRY | Sleep until activated (loading state for transports). A human, uncarried sentry wakes to report an unreported enemy in sight (`Unit.wakeFromSentry`); Skip puts it back on sentry |
| UNLOAD | For transport: enter unloading mode. For carried unit: activate it |
| PATROL | Move between waypoints (LINEAR or LOOP) |
| ATTACK | Move to target for attack |
| ESCORT | Follow another unit |
| HEAD_HOME | Pathfind to nearest friendly city |
| SKIPTURN | Explicitly skip one turn |
| DISBAND | Remove the unit |
| Directional | MOVE_EAST, MOVE_WEST, etc. - single hex in a direction |

### Group orders

Shift+drag on the map draws a rectangle; the current player's uncarried units inside it get one order (`GroupOrderDialog`): Move, Sleep, Wake, Skip turn, Land (aircraft aloft only). A mixed rectangle asks which of Land/Sea/Air to apply it to. Move switches to `GroupMoveMode` to pick a hex; the group converges on it, each unit taking the nearest free hex it can travel on (`GroupOrders.convergeTargets`). Orders are given on the game thread by `GroupOrderCommand`.

Orders return `ResponseCode`: STEP_COMPLETE, TURN_COMPLETE, ORDER_AND_TURN_COMPLETE, ORDER_COMPLETE, YIELD_PASS, DIED, BLOCKED, CANCEL_ORDER.

## Architecture

### Threading Model

The game runs on its own thread. When it needs human input, it enters `AWAITING_ORDERS` and polls a `ConcurrentLinkedQueue<GameCommand>`. The UI submits commands to this queue from the EDT.

### Key Layers

1. **Game model** (`com.developingstorm.games.sad`) - Unit, Game, City, Board, Player, Order, Type
2. **Orders** (`...orders`) - Concrete Order subclasses (Move, Explore, Sentry, etc.)
3. **Commands** (`...commands`) - GameCommand pattern for thread-safe UI-to-game communication (AssignOrderCommand, ResumeGameCommand, etc.)
4. **Controller** (`...controller`) - GameController (writes, queued to game thread) + GameQueryService (reads, any thread)
5. **Events** (`...events`) - GameEventBus with ~20 event types, CopyOnWriteArrayList for thread safety, marshalled to EDT
6. **AI** (`...brain`) - RobotBrain -> General -> type-specific Captains (InfantryCaptain, TransportCaptain, etc.) + Battleplan + OperationsCoordinator. Production (`Battleplan.productionChoice`): a city builds only land units (infantry, an armor per two infantry) while its continent has unexplored land or unowned cities (`hasLandWorkLeft`). A contested continent (`isContested`: an enemy city or a seen enemy land unit on it) builds land units to hold, but its ports build transports (one per six infantry) while there is uncontested space to expand into (`hasExpansionSpace`), and a transport under way is kept; other sea/air builds there switch to land units at once (`mustRechoose`, `RobotBrain.startNewTurn`). Every port building transports on a continent with more than one city is paired (`ProductionPair`, rebuilt each turn) with a feeder: the nearest free inland city of the robot's there, else another port not building transports. The feeder builds only land units (switching at once) and each unit it builds is staged straight to the port (`LandCaptain`, STAGE commitment). Opening (`Battleplan.isEarlyExpansion`): until the robot holds 12 cities (`Tuning.EARLY_EXPANSION_CITIES`) it builds only infantry and transports (a port on a conquered continent builds a transport while there are fewer than one per six infantry); `Battleplan.mustRechoose` replaces any build that breaks these rules at once. Transports (`TransportCaptain`): a loaded transport sails at once (no waiting for an escort), but tops up at its port while land units staging there are within 5 hexes; it unloads only where some cargo can step ashore. Expansion unloading points (`Battleplan.calcExpandUnloadingLocations`) are coast hexes next to a free land hex, on continents with cities to take or on sighted, unexplored land (10+ hexes) holding no city of ours. Invasion operations give up after 8 turns of gathering (20 in later phases); in the landing phase the transport's and cargo's own captains unload and disembark
7. **UI** - JavaFX (`...fx`) with MapCanvasModeManager + mode strategy pattern. Swing UI (`...ui`) is legacy. The right sidebar has a mini map (`fx.MiniMap`): explored terrain only (everything with no human), no units, a box for the map view; click or drag to recentre. Continents are coloured by city control (`fx.ContinentControl`): owner's colour if they hold every city, a lighter shade if some are unowned, diagonal bands of the owners' colours if two or more players hold cities there

### Human vs AI Player

- `Player` is the human player class. `Robot extends Player` is the AI.
- `Player.isRobot()` returns false; `Robot.isRobot()` returns true
- Human: `unitsNeedOrders()` pauses game, selects a unit, waits for UI input
- Robot: `unitsNeedOrders()` consults the brain/captain system for each unit
- The UI draws the view of `Game.getHumanPlayer()`, the first human. In a robot-only game it is null and the map is in god mode: no fog, every player's units shown

### Key Patterns

- **Hex adjacency**: Always use `Location.getRing(1)` for neighbors. Never use `dx/dy` loops (that's square grid).
- **Stacking**: Always use `Game.canPlaceUnit(unit, location)`. Never check `size() < N` directly.
- **Flyweight locations**: `Location.get(x, y)` returns cached instances. Equality is reference-safe.
- **Save/Load**: ZIP-based format via GameStateSerializer/UnitSerializer. Carry relationships restored in two passes (create units, then resolve ID references).

### Robot tuning

- The robot's numbers live in one table, `brain.Tuning` (name, default, description): opening city count, infantry per transport/armor, naval mix, threat level, transport wait radius, operation limits, engage radius and so on. Code reads them through `Battleplan.tune(...)` / `AIConfiguration.tune(...)`
- An AI config JSON can override any of them in a `"tuning": { "NAME": value }` object
- `AITestCLI sweep --param NAME|all [--values a,b,c] [--games N] [--turn-limit T] [--map MedMap|BorderLand|generated] [--seed S]` plays a robot with each value against default robots, both sides of every seeded map, and reports its share of the cities at the end (50% = same as default), with standard error, mean cities, wins and losses. Games are not fully deterministic per seed, so read differences within about two standard errors as noise

## Build and Test

```
mvn clean compile    # Build
mvn clean test       # Build + run all tests (42 tests)
```
### Patrols
- `Patrol` is a type of order that instructs a unit to move between a set of waypoints. If the waypoints complete a loop, the unit should continue patrolling indefinitely.  If the waypoints do not complete a loop, the unit should reverse direction when reaching the end.
- An aircraft keeps its patrol when it lands in its own city (other orders end there); landing ends its turn and it refuels.
- An aircraft starts or continues a leg only if its fuel covers the leg plus the trip from the waypoint to the nearest friendly city; otherwise it heads home and resumes after refuelling. A leg out of range on a full tank cancels the patrol.
- A human patrol stops to report unreported enemies in sight (`PatrolLookout.patrolSighting`); air and sea patrols ignore land units
- The map marks every unit on a patrol with a looping arrow at the top left: cyan while patrolling, amber when stopped to report.

### Escorts
- `Escort` is a type of order that instructs a unit to follow another unit. The escorting unit should move towards the escorted unit and maintain a specified distance.
