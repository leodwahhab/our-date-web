package com.ourdate.api.places.provider.osm;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.ourdate.api.places.provider.PlaceCategory;
import org.springframework.util.StringUtils;

/** Mapping between our {@link PlaceCategory} and OpenStreetMap tags. */
final class OsmTags {

	static final String PROVIDER = "osm";

	/** OSM key and the values that mean each category. */
	record Tag(String key, List<String> values) {
	}

	static final Map<PlaceCategory, Tag> CATEGORY_TAGS = new EnumMap<>(Map.of(
			PlaceCategory.RESTAURANT, new Tag("amenity", List.of("restaurant")),
			PlaceCategory.BAR, new Tag("amenity", List.of("bar", "pub", "biergarten")),
			PlaceCategory.CLUB, new Tag("amenity", List.of("nightclub")),
			PlaceCategory.CAFE, new Tag("amenity", List.of("cafe")),
			PlaceCategory.PARK, new Tag("leisure", List.of("park")),
			PlaceCategory.THEATER, new Tag("amenity", List.of("theatre")),
			PlaceCategory.CINEMA, new Tag("amenity", List.of("cinema")),
			PlaceCategory.MUSEUM, new Tag("tourism", List.of("museum", "gallery"))));

	private OsmTags() {
	}

	/** Our category for an OSM key/value pair, or {@link PlaceCategory#OTHER}. */
	static PlaceCategory category(String key, String value) {
		if (key == null || value == null) {
			return PlaceCategory.OTHER;
		}
		return CATEGORY_TAGS.entrySet()
			.stream()
			.filter(e -> e.getValue().key().equals(key) && e.getValue().values().contains(value))
			.map(Map.Entry::getKey)
			.findFirst()
			.orElse(PlaceCategory.OTHER);
	}

	/** Our category for a full tag set (the first matching key wins). */
	static PlaceCategory category(Map<String, String> tags) {
		return Stream.of("amenity", "leisure", "tourism")
			.map(key -> category(key, tags.get(key)))
			.filter(c -> c != PlaceCategory.OTHER)
			.findFirst()
			.orElse(PlaceCategory.OTHER);
	}

	/** The Overpass QL filter for a category, e.g. {@code ["amenity"~"^(bar|pub)$"]}. */
	static String overpassFilter(PlaceCategory category) {
		Tag tag = CATEGORY_TAGS.get(category);
		if (tag == null) {
			throw new IllegalArgumentException("No OSM tags for " + category);
		}
		if (tag.values().size() == 1) {
			return "[\"" + tag.key() + "\"=\"" + tag.values().get(0) + "\"]";
		}
		return "[\"" + tag.key() + "\"~\"^(" + String.join("|", tag.values()) + ")$\"]";
	}

	/** {@code N123} / {@code W123} / {@code R123} from an element type and id. */
	static String providerId(String type, long id) {
		String prefix = switch (type) {
			case "node", "N", "n" -> "N";
			case "way", "W", "w" -> "W";
			case "relation", "R", "r" -> "R";
			default -> throw new IllegalArgumentException("Unknown OSM type " + type);
		};
		return prefix + id;
	}

	/** One-line address from parts, skipping blanks: "street, number, district, city". */
	static String address(String street, String number, String district, String city) {
		String streetLine = StringUtils.hasText(street)
				? (StringUtils.hasText(number) ? street + ", " + number : street) : null;
		String line = Stream.of(streetLine, district, city)
			.filter(StringUtils::hasText)
			.distinct()
			.collect(Collectors.joining(", "));
		return line.isEmpty() ? null : line;
	}

	static String address(Map<String, String> tags) {
		return address(tags.get("addr:street"), tags.get("addr:housenumber"), tags.get("addr:suburb"),
				tags.get("addr:city"));
	}

}
