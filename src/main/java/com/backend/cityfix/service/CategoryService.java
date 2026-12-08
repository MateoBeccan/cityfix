package com.backend.cityfix.service;

import com.backend.cityfix.dto.CatalogRequests;
import com.backend.cityfix.model.Category;
import com.backend.cityfix.repository.CategoryRepository;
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
public class CategoryService {
    private final CategoryRepository repository;

    public List<Category> getAll(Pageable page) {
        return repository.findAll(page).getContent();
    }

    public Optional<Category> getById(Long id) {
        return repository.findById(id);
    }

    public Category create(CatalogRequests.Category request) {
        var entry = new Category();
        entry.setNombre(request.nombre().strip());
        entry.setDescripcion(request.descripcion());
        return repository.save(entry);
    }

    @Transactional
    public Category update(Long id, CatalogRequests.Category request) {
        var entry = requireEntry(id);
        entry.setNombre(request.nombre().strip());
        entry.setDescripcion(request.descripcion());
        return entry;
    }

    @Transactional
    public void delete(Long id) {
        var entry = requireEntry(id);
        repository.delete(entry);
    }

    private Category requireEntry(Long id) {
        return repository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
