package com.homecinema.catalog.provider;

import lombok.Data;
import java.util.List;

@Data
public class SearchResult {
    private List<TitleMetadata> results;
    private int totalResults;
    private int totalPages;
    private int page;
}
