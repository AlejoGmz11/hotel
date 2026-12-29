package ar.posada.listing;

/** @param average null si todavía no hay reseñas */
record Rating(Double average, long count) {

    static final Rating NONE = new Rating(null, 0);
}
