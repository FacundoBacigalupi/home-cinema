package com.homecinema.media.model;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import org.springframework.transaction.annotation.Transactional;

@Repository
public interface MediaTrackRepository extends JpaRepository<MediaTrack, Long> {
    List<MediaTrack> findByMediaFile(MediaFile mediaFile);
    List<MediaTrack> findByMediaFileAndType(MediaFile mediaFile, MediaTrack.Type type);
    @Transactional
    void deleteByMediaFile(MediaFile mediaFile);
}
