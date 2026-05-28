package com.homecinema.catalog.provider;

import lombok.Data;
import java.util.List;

@Data
public class TitleMetadata {
    private String externalId;
    private String type;
    private String title;
    private String originalTitle;
    private String overview;
    private String releaseDate;
    private String posterPath;
    private String backdropPath;
    private String originalLanguage;
    private Double voteAverage;
    private Integer voteCount;
    private Double popularity;
    private List<String> genreIds;
    private List<GenreMetadata> genres;
}
