package com.backend.cityfix.repository;

import com.backend.cityfix.model.Claim;
import com.backend.cityfix.model.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ClaimRepository extends JpaRepository<Claim, Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Claim c where c.id = :id")
    java.util.Optional<Claim> findLockedById(Long id);

    boolean existsByIdAndUsuarioId(Long id, Long userId);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"usuario", "categoria", "estado"})
    List<Claim> findByUsuario(User usuario, Pageable pageable);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"usuario", "categoria", "estado"})
    Page<Claim> findAll(Pageable pageable);
    @Query("""
        SELECT c FROM Claim c
        WHERE c.estado.nombre = COALESCE(:estado, c.estado.nombre)
        AND c.categoria.nombre = COALESCE(:categoria, c.categoria.nombre)
        """)
    List<Claim> findByEstadoAndCategoria(@org.springframework.lang.Nullable String estado,
                                         @org.springframework.lang.Nullable String categoria,
                                         org.springframework.data.domain.Sort sort);

    @Query("""
        SELECT c FROM Claim c
        WHERE c.estado.nombre = COALESCE(NULLIF(:estado, ''), c.estado.nombre)
        AND c.categoria.nombre = COALESCE(NULLIF(:categoria, ''), c.categoria.nombre)
        """)
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"usuario", "categoria", "estado"})
    Page<Claim> findByEstadoAndCategoria(@org.springframework.lang.Nullable String estado,
                                         @org.springframework.lang.Nullable String categoria,
                                         Pageable pageable);



}
