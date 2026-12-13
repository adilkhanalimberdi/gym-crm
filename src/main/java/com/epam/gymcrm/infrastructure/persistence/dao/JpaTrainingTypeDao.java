package com.epam.gymcrm.infrastructure.persistence.dao;

import com.epam.gymcrm.dao.TrainingTypeDao;
import com.epam.gymcrm.infrastructure.persistence.entity.TrainingTypeEntity;
import com.epam.gymcrm.infrastructure.persistence.mapper.EntityMapper;
import com.epam.gymcrm.model.TrainingType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class JpaTrainingTypeDao implements TrainingTypeDao {

    private final EntityMapper mapper;

    @PersistenceContext
    private EntityManager entityManager;

    public JpaTrainingTypeDao(EntityMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public Optional<TrainingType> findById(Long id) {
        return Optional.ofNullable(entityManager.find(TrainingTypeEntity.class, id))
                .map(mapper::toDomain);
    }

    @Override
    public List<TrainingType> findAll() {
        return entityManager
                .createQuery("select t from TrainingTypeEntity t order by t.id", TrainingTypeEntity.class)
                .getResultStream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public long count() {
        return entityManager
                .createQuery("select count(t) from TrainingTypeEntity t", Long.class)
                .getSingleResult();
    }
}
