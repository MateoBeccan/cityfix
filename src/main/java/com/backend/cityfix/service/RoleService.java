package com.backend.cityfix.service;

import com.backend.cityfix.dto.CatalogRequests;
import com.backend.cityfix.model.Role;
import com.backend.cityfix.repository.RoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class RoleService {
    private final RoleRepository repository;

    public List<Role> getAll(Pageable page) {
        return repository.findAll(page).getContent();
    }

    public Optional<Role> getById(Long id) {
        return repository.findById(id);
    }

    public Role create(CatalogRequests.Name request) {
        var entry = new Role();
        entry.setNombre(request.nombre().strip());
        return repository.save(entry);
    }

    @Transactional
    public Role update(Long id, CatalogRequests.Name request) {
        var entry = requireEntry(id);
        protectSeed(entry);
        entry.setNombre(request.nombre().strip());
        return entry;
    }

    @Transactional
    public void delete(Long id) {
        var entry = requireEntry(id);
        protectSeed(entry);
        repository.delete(entry);
    }

    private Role requireEntry(Long id) {
        return repository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
    private void protectSeed(Role role) {
        if (java.util.Set.of("ADMIN", "OPERADOR", "CIUDADANO").contains(role.getNombre())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
    }
}
