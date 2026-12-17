package com.developingstorm.games.sad.brain;

import com.developingstorm.games.hexboard.Location;
import com.developingstorm.games.sad.City;

/**
 * A port building transports and the city on its continent dedicated to feeding it: the
 * feeder builds only land units, and each one goes straight to the port to board.
 * The feeder is inland when the continent has a free inland city, otherwise another port.
 */
public class ProductionPair {

    private final City coastalCity; // Builds transports
    private final City feederCity; // Builds land units for the port
    private final int distance;

    public ProductionPair(City coastalCity, City feederCity, int distance) {
        if (!coastalCity.isCoastal()) {
            throw new IllegalArgumentException("Coastal city must be coastal: " + coastalCity);
        }
        if (coastalCity.equals(feederCity)) {
            throw new IllegalArgumentException("A port cannot feed itself: " + coastalCity);
        }
        this.coastalCity = coastalCity;
        this.feederCity = feederCity;
        this.distance = distance;
    }

    public City getCoastalCity() {
        return coastalCity;
    }

    public City getFeederCity() {
        return feederCity;
    }

    public int getDistance() {
        return distance;
    }

    public boolean contains(City city) {
        return city.equals(coastalCity) || city.equals(feederCity);
    }

    /** Where the feeder's units gather: the port. */
    public Location getRallyPoint() {
        return coastalCity.getLocation();
    }

    @Override
    public String toString() {
        return String.format("ProductionPair[coastal=%s, feeder=%s, dist=%d]",
            coastalCity.getLocation(), feederCity.getLocation(), distance);
    }
}
