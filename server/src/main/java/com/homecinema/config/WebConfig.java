package com.homecinema.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final AppProperties props;

    public WebConfig(AppProperties props) {
        this.props = props;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // Poster images from cache
        registry.addResourceHandler("/posters/**")
                .addResourceLocations("file:" + props.getPoster().getCachePath() + "/")
                .setCachePeriod(86400);

        // React SPA - serve index.html for all non-API routes
        registry.addResourceHandler("/**")
                .addResourceLocations("classpath:/static/")
                .setCachePeriod(0);
    }

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        // Forward all non-API routes to React SPA
        registry.addViewController("/").setViewName("forward:/index.html");
        registry.addViewController("/search").setViewName("forward:/index.html");
        registry.addViewController("/library").setViewName("forward:/index.html");
        registry.addViewController("/requests").setViewName("forward:/index.html");
        registry.addViewController("/settings").setViewName("forward:/index.html");
        registry.addViewController("/admin").setViewName("forward:/index.html");
        registry.addViewController("/profiles").setViewName("forward:/index.html");
        registry.addViewController("/title/**").setViewName("forward:/index.html");
        registry.addViewController("/watch/**").setViewName("forward:/index.html");
        registry.addViewController("/tv").setViewName("forward:/index.html");
    }
}
