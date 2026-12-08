package com.backend.cityfix.service;

import com.backend.cityfix.dto.CatalogRequests;
import com.backend.cityfix.model.Status;
import com.backend.cityfix.repository.StatusRepository;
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
public class StatusService {
    private final StatusRepository repository;

    public List<Status> getAll(Pageable page) {
        return repository.findAll(page).getContent();
    }

    public Optional<Status> getById(Long id) {
        return repository.findById(id);
    }

    public Status create(CatalogRequests.Name request) {
        var entry = new Status();
        entry.setNombre(request.nombre().strip());
        return repository.save(entry);
    }

    @Transactional
    public Status update(Long id, CatalogRequests.Name request) {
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

    private Status requireEntry(Long id) {
        return repository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
    private void protectSeed(Status status) {
        if ("Pendiente".equalsIgnoreCase(status.getNombre())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
    }
}
