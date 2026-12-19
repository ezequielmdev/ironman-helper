package com.mootrius.ironmanhelper.gear;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Central registry of verified RuneLite 1.13.10 cosmetic recolors, ornament kits, Deadman kits,
 * Trouver parchment (l) locks, NMZ/Soul Wars/PvP Arena imbues, charged/corrupted variants,
 * Max cape combines, and direct consumed evolutions so recolored/kitted/upgraded gear is always
 * recognized accurately in both the Gear Progression Map and Guide step evaluation.
 */
public final class GearVariantRegistry
{
	private static final Map<Integer, Set<Integer>> EQUIVALENTS = new HashMap<>();

	static
	{
		// Graceful pieces: base + worn + all Kourend houses + Skillcape/Brimhaven + Hallowed Sepulchre + Trailblazer + Adventurer + Wyrm + Fremennik
		reg(11850, 11851, 13579, 13580, 13591, 13592, 13603, 13604, 13615, 13616, 13627, 13628, 13667, 13668,
			21061, 21063, 24743, 24745, 25069, 25071, 27444, 27446, 30045, 30047, 35039, 35041); // Graceful hood
		reg(11852, 11853, 13581, 13582, 13593, 13594, 13605, 13606, 13617, 13618, 13629, 13630, 13669, 13670,
			21064, 21066, 24746, 24748, 25072, 25074, 27447, 27449, 30048, 30050, 35042, 35044); // Graceful cape
		reg(11854, 11855, 13583, 13584, 13595, 13596, 13607, 13608, 13619, 13620, 13631, 13632, 13671, 13672,
			21067, 21069, 24749, 24751, 25075, 25077, 27450, 27452, 30051, 30053, 35045, 35047); // Graceful top
		reg(11856, 11857, 13585, 13586, 13597, 13598, 13609, 13610, 13621, 13622, 13633, 13634, 13673, 13674,
			21070, 21072, 24752, 24754, 25078, 25080, 27453, 27455, 30054, 30056, 35048, 35050); // Graceful legs
		reg(11858, 11859, 13587, 13588, 13599, 13600, 13611, 13612, 13623, 13624, 13635, 13636, 13675, 13676,
			21073, 21075, 24755, 24757, 25081, 25083, 27456, 27458, 30057, 30059, 35051, 35053); // Graceful gloves
		reg(11860, 11861, 13589, 13590, 13601, 13602, 13613, 13614, 13625, 13626, 13637, 13638, 13677, 13678,
			21076, 21078, 24758, 24760, 25084, 25086, 27459, 27461, 30060, 30062, 35054, 35056); // Graceful boots

		// Mage Arena I & II God Capes (base, Trouver (l), Max Cape combines, Deadman MA2 kit variants)
		reg(2412, 13331, 21791, 24248, 21776, 24232, 29617, 34607); // Saradomin cape + MA2 + Deadman + Max
		reg(2413, 13335, 21793, 24249, 21784, 24234, 29615, 34607); // Guthix cape + MA2 + Deadman + Max
		reg(2414, 13333, 21795, 24250, 21780, 24233, 29613, 34607); // Zamorak cape + MA2 + Deadman + Max
		reg(21791, 24248, 21776, 24232, 29617, 34607);              // Imbued Saradomin cape + Deadman + Max + Trouver
		reg(21793, 24249, 21784, 24234, 29615, 34607);              // Imbued Guthix cape + Deadman + Max + Trouver
		reg(21795, 24250, 21780, 24233, 29613, 34607);              // Imbued Zamorak cape + Deadman + Max + Trouver

		// Rune pouch -> Trouver (l) + Divine rune pouch + Divine (l)
		reg(12791, 24416, 27281, 27509);
		reg(27279, 27281, 27509);

		// Slayer helmet (i): ALL recolors (Black, Green, Red, Purple, Turquoise, Hydra, Twisted, Jad/TzTok, Verzik/Vampyric, Zuk/TzKal, Araxyte, Oathplate, Radiant) + NMZ/SW/PvP Arena
		int[] allSlayerHelms = {
			11864, 11865, 19639, 19641, 19643, 19645, 19647, 19649, 21264, 21266,
			21888, 21890, 23073, 23075, 24370, 24444,
			25177, 25179, 25181, 25183, 25185, 25187, 25189, 25191,
			25898, 25900, 25902, 25904, 25906, 25908, 25910, 25912, 25914,
			26674, 26675, 26676, 26677, 26678, 26679, 26680, 26681, 26682, 26683, 26684,
			29816, 29818, 29820, 29822,
			33338, 33340, 33439, 33441, 33443, 33445, 33447, 33449
		};
		reg(11865, allSlayerHelms);

		// Black mask: all charges 1..10, uncharged, NMZ/SW/PvP Arena imbues + any Slayer helmet
		reg(8901, 8903, 8905, 8907, 8909, 8911, 8913, 8915, 8917, 8919, 8921,
			11774, 11775, 11776, 11777, 11778, 11779, 11780, 11781, 11782, 11783, 11784,
			25266, 25267, 25268, 25269, 25270, 25271, 25272, 25273, 25274, 25275, 25276,
			26771, 26772, 26773, 26774, 26775, 26776, 26777, 26778, 26779, 26780, 26781);
		reg(8901, allSlayerHelms);

		// Crystal armour (all 8 Elven clan recolors + Deadman recolor + inactive)
		reg(23971, 23973, 27705, 27707, 27717, 27719, 27729, 27731, 27741, 27743, 27753, 27755, 27765, 27767, 27777, 27779, 33031, 33033);
		reg(23975, 23977, 27697, 27699, 27709, 27711, 27721, 27723, 27733, 27735, 27745, 27747, 27757, 27759, 27769, 27771, 33023, 33025);
		reg(23979, 23981, 27701, 27703, 27713, 27715, 27725, 27727, 27737, 27739, 27749, 27751, 27761, 27763, 27773, 27775, 33027, 33029);

		// Bowfa (inactive, active, corrupted, all 7 clan recolors + Deadman)
		reg(25867, 25862, 25865, 25859, 25884, 25886, 25888, 25890, 25892, 25894, 25896, 33021);

		// Open / closed / upgraded utility & skilling containers (players usually leave these open in bank/inv!)
		reg(25582, 25584, 25585, 25587);           // Fish barrel + Open + Fish sack barrel (closed/open)
		reg(13226, 24478, 33135, 33137);           // Herb sack + Open + Silk-lined herb sack (closed/open)
		reg(12019, 24480, 25627);                              // Coal bag + Open coal bag
		reg(12020, 24481, 25628, 33384, 33386, 33393, 33395);  // Gem bag + Open + Gem pouch/sack (closed/open)
		reg(13639, 24482);                                     // Seed box + Open seed box
		reg(24882, 25629);                         // Plank sack

		// Void Knight armour (base, Trouver (l), Shattered Relics (or)/(lor), and Elite Void upgrades)
		reg(8839, 24177, 26463, 27000, 13072, 24178, 26469, 27003); // Void knight top -> Elite / (l) / (or)
		reg(8840, 24179, 26465, 27001, 13073, 24180, 26471, 27004); // Void knight robe -> Elite / (l) / (or)
		reg(8842, 24182, 26467, 27002);                              // Void knight gloves + (l)/(or)
		reg(11665, 24185, 26477, 27007);                             // Void melee helm + (l)/(or)
		reg(11664, 24184, 26475, 27006);                             // Void ranger helm + (l)/(or)
		reg(11663, 24183, 26473, 27005);                             // Void mage helm + (l)/(or)

		// Perilous Moons armour (fresh, degraded-in-use, broken)
		reg(29022, 29043, 29067, 29846); // Blood moon chestplate
		reg(29025, 29045, 29070, 29847); // Blood moon tassets
		reg(29028, 29047, 29073, 29848); // Blood moon helm
		reg(28997, 29850);               // Dual macuahuitl
		reg(29013, 29037, 29058, 29843); // Blue moon chestplate
		reg(29016, 29039, 29061, 29844); // Blue moon tassets
		reg(29019, 29041, 29064, 29845); // Blue moon helm
		reg(28988, 29849);               // Blue moon spear
		reg(29004, 29031, 29049, 29840); // Eclipse moon chestplate
		reg(29007, 29033, 29052, 29841); // Eclipse moon tassets
		reg(29010, 29035, 29055, 29842); // Eclipse moon helm
		reg(29000, 29851);               // Eclipse atlatl

		// Combat kits, Trouver (l), imbues, and direct consumed evolutions
		reg(4587, 20000, 28031);                                               // Dragon scimitar + (or) + corrupted
		reg(10551, 24175, 28067, 28069);                                       // Fighter torso + (l) + corrupted
		reg(12954, 19722, 24143, 27008, 22322, 22477, 24186, 27550, 27552);    // Dragon defender + (t)/(l) + Avernic
		reg(22322, 22477, 22441, 24186, 27550, 27551, 27552);                  // Avernic defender + (l) + kits
		reg(6570, 24223, 13329, 24134, 21295, 24224, 21285, 24133);            // Fire cape + (l) + Fire max + Infernal cape + Max
		reg(21295, 24224, 21285, 24133);                                       // Infernal cape + (l) + Infernal max cape
		reg(22109, 24222, 27374, 27376, 21898, 24135, 27363, 27365);           // Ava's assembler + Masori + Max + (l)
		reg(28951, 28947, 28949, 28953, 28955, 28957, 28902, 28906);           // Dizana's quiver + blessed + max + (l)
		reg(9813, 13068);                                                      // Quest point cape + (t)
		reg(11840, 22234, 28055, 13239, 31091, 31094, 31095, 31097);           // Dragon boots + (g) + Primordial + Avernic treads
		reg(11804, 20370, 20782, 21060);                                       // Bandos godsword + (or)
		reg(11773, 6737, 25264, 26770, 28307, 25485);                          // Berserker ring (i) + SW/PvPA + Ultor
		reg(28307, 25485);                                                     // Ultor ring
		reg(28310, 25487);                                                     // Venator ring
		reg(28313, 25486);                                                     // Magus ring
		reg(28316, 25488);                                                     // Bellator ring
		reg(12018, 25278, 26782);                                              // Salve amulet (ei) + SW/PvPA
		reg(6585, 12436, 24780);                                               // Amulet of fury + (or) + Blood fury
		reg(19553, 20366, 27173, 29801, 29804);                                // Amulet of torture + (or) + Rancour
		reg(29801, 29804);                                                     // Amulet of rancour + (s)
		reg(19547, 22249, 27172);                                              // Necklace of anguish + (or)
		reg(19544, 23444, 27171, 31106);                                       // Tormented bracelet + (or) + Confliction gauntlets
		reg(6920, 13235, 31093, 31095, 31096, 31097);                          // Infinity boots -> Eternal boots -> Avernic treads
		reg(10828, 28070, 24271);                                              // Helm of neitiznot + (or) -> Neitiznot faceguard
		reg(12929, 12931, 13196, 13197, 13198, 13199);                         // Serpentine helm (uncharged/charged) + Tanzanite / Magma mutagen
		reg(12931, 12929, 13196, 13197, 13198, 13199);                         // Serpentine helm + uncharged + Tanzanite / Magma mutagen
		reg(19550, 19710, 20655, 20657, 25246, 25248, 26761, 26762);           // Ring of suffering (i)/(ri)
		reg(4151, 12773, 12774, 12006);                                        // Abyssal whip + volcanic/frozen + tentacle
		reg(11907, 11905, 11908, 22288, 22290, 33322, 33323, 33326, 33328, 33434, 12899, 12900, 22292, 22294, 33314, 33316, 33318, 33320); // Trident of the seas -> swamp + (e) + (or)
		reg(12932, 12899, 12900, 22292, 22294, 33314, 33316, 33318, 33320);    // Magic fang / Trident of the swamp + (e) + (or)
		reg(12924, 12926, 28687, 28688);                                       // Toxic blowpipe + loaded + blazing (or)
		reg(11889, 11824, 22978);                                              // Zammy hasta + spear + DHL
		reg(11785, 26374);                                                     // Armadyl crossbow + ZCB
		reg(11832, 26718, 26384, 28256, 30303);                                // Bandos chestplate + Torva
		reg(11834, 23646, 26719, 26386, 28258, 30304);                         // Bandos tassets + Torva
		reg(26382, 28254, 30302);                                              // Torva full helm + Blood Torva
		reg(26384, 28256, 30303);                                              // Torva platebody + Blood Torva
		reg(26386, 28258, 30304);                                              // Torva platelegs + Blood Torva
		reg(28338, 25484, 33335);                                              // Soulreaper axe + (or)
		reg(29796, 33178);                                                     // Noxious halberd
		reg(6914, 21006, 23626);                                               // Master wand -> Kodai wand
		reg(21006, 23626);                                                     // Kodai wand
		reg(27610, 27612);                                                     // Venator bow + uncharged
		reg(26241, 30437);                                                     // Virtus mask + Echo
		reg(26243, 30439);                                                     // Virtus robe top + Echo
		reg(26245, 30441);                                                     // Virtus robe bottom + Echo
		reg(22323, 22481, 25731, 25733);                                       // Sanguinesti staff + uncharged + Holy
		reg(21018, 24664);                                                     // Ancestral hat + Twisted
		reg(21021, 24666);                                                     // Ancestral robe top + Twisted
		reg(21024, 24668);                                                     // Ancestral robe bottom + Twisted
		reg(13652, 26708, 28039);                                              // Dragon claws + (or) + corrupted
		reg(21012, 25916, 25918);                                              // Dragon hunter crossbow + (t) + (b)
		reg(21003, 27100);                                                     // Elder maul + (or)
		reg(27289, 27291);                                                     // Jewel of the sun -> Keris partisan of the sun
		reg(27226, 27235);                                                     // Masori mask + (f)
		reg(27229, 27238);                                                     // Masori body + (f)
		reg(27232, 27241);                                                     // Masori chaps + (f)
		reg(25985, 27251, 27253);                                              // Elidinis' ward + (f) + (or)
		reg(27275, 27277);                                                     // Tumeken's shadow + uncharged
		reg(31088, 31091, 31092, 31093, 31094, 31095, 31096, 31097);           // Avernic treads + crystal-infused / max
		reg(31113, 31115);                                                     // Eye of ayak + uncharged
		reg(31109, 31106);                                                     // Mokhaiotl cloth -> Confliction gauntlets
		reg(22550, 22547, 27652, 27655);                                       // Craw's bow + (u) -> Webweaver bow
		reg(22545, 22542, 27657, 27660);                                       // Viggora's chainmace + (u) -> Ursine chainmace
		reg(22555, 22552, 27785, 27788, 27662, 27665, 27676, 27679);           // Thammaron's sceptre -> Accursed sceptre
		reg(27684, 27690, 29607);                                              // Voidwaker blade -> Voidwaker (+ Deadman)
		reg(27687, 27690, 29607);                                              // Voidwaker gem -> Voidwaker (+ Deadman)
		reg(27681, 27690, 29607);                                              // Voidwaker hilt -> Voidwaker (+ Deadman)
		reg(27690, 29607);                                                     // Voidwaker + Deadman kit
		reg(21000, 33188);                                                     // Twisted buckler
		reg(30750, 30777);                                                     // Oathplate helm + Radiant
		reg(30753, 30779);                                                     // Oathplate chest + Radiant
		reg(30756, 30781);                                                     // Oathplate legs + Radiant
		reg(22325, 22486, 25736, 25738, 25739, 25741);                         // Scythe of vitur + Holy / Sanguine
		reg(26219, 27246);                                                     // Osmumten's fang + (or)
		reg(28585, 28583);                                                     // Warped sceptre + uncharged
		reg(34715, 34717);                                                     // The Obligator + uncharged
		reg(34725, 34727);                                                     // Zorya's tome + uncharged
	}

	private GearVariantRegistry()
	{
	}

	private static void reg(int baseId, int... variants)
	{
		Set<Integer> set = EQUIVALENTS.computeIfAbsent(baseId, k -> new LinkedHashSet<>());
		set.add(baseId);
		for (int v : variants)
		{
			if (v > 0)
			{
				set.add(v);
			}
		}
	}

	/**
	 * Returns all equivalent item IDs (including {@code itemId} itself) recognized as satisfying
	 * ownership of {@code itemId} (recolors, kits, imbues, Trouver locks, and direct evolutions).
	 */
	public static Set<Integer> getEquivalentItemIds(int itemId)
	{
		Set<Integer> set = EQUIVALENTS.get(itemId);
		if (set == null)
		{
			return itemId > 0 ? Collections.singleton(itemId) : Collections.emptySet();
		}
		return Collections.unmodifiableSet(set);
	}
}
