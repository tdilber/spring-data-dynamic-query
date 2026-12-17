package com.beyt.jdq.jpa.testenv.repository;

import com.beyt.jdq.jpa.repository.JpaDynamicQueryRepository;
import com.beyt.jdq.jpa.testenv.entity.update.VersionedNote;

public interface VersionedNoteRepository extends JpaDynamicQueryRepository<VersionedNote, Long> {
}
