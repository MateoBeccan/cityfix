package com.backend.cityfix.service;

import com.backend.cityfix.dto.ClaimDTO;
import com.backend.cityfix.dto.ClaimRequestDTO;
import com.backend.cityfix.model.*;
import com.backend.cityfix.repository.*;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class ClaimService {

    private final ClaimRepository repository;
    private final UserRepository userRepository;
    private final StatusRepository statusRepository;
    private final ClaimHistoryRepository claimHistoryRepository;
    private final CommentRepository commentRepository;
    private final LikeRepository likeRepository;
    private final CategoryRepository categoryRepository;
    private final NotificationService notificationService;

    // 🆕 agregamos NotificationRepository
    private final NotificationRepository notificationRepository;

    public ClaimService(
            ClaimRepository repository,
            UserRepository userRepository,
            StatusRepository statusRepository,
            ClaimHistoryRepository claimHistoryRepository,
            CommentRepository commentRepository,
            LikeRepository likeRepository,
            CategoryRepository categoryRepository,
            NotificationService notificationService,
            NotificationRepository notificationRepository   // 🆕
    ) {
        this.repository = repository;
        this.userRepository = userRepository;
        this.statusRepository = statusRepository;
        this.claimHistoryRepository = claimHistoryRepository;
        this.commentRepository = commentRepository;
        this.likeRepository = likeRepository;
        this.categoryRepository = categoryRepository;
        this.notificationService = notificationService;
        this.notificationRepository = notificationRepository; // 🆕
    }

    // ---------------------------------------------------------
    // 📌 Obtener reclamos
    // ---------------------------------------------------------
    public List<Claim> getAll(Pageable pageable) {
        return repository.findAll(pageable).getContent();
    }

    public Optional<Claim> getById(Long id) {
        return repository.findById(id);
    }

    public boolean isOwner(Long claimId, Long userId) {
        if (!repository.existsByIdAndUsuarioId(claimId, userId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return true;
    }

    // ---------------------------------------------------------
    // ✏ Crear reclamo
    // ---------------------------------------------------------
    public Claim createForUser(ClaimRequestDTO dto, Long userId) {
        if (dto == null) throw new IllegalArgumentException("Datos inválidos");

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        Category category = categoryRepository.findById(dto.getCategoriaId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        Status pendiente = statusRepository.findByNombreIgnoreCase("Pendiente")
                .orElseThrow(() -> new IllegalStateException("Falta el estado inicial Pendiente"));

        Claim claim = Claim.builder()
                .titulo(dto.getTitulo())
                .descripcion(dto.getDescripcion())
                .ubicacion(dto.getUbicacion())
                .imagenUrl(dto.getImagenUrl())
                .categoria(category)
                .estado(pendiente)
                .usuario(user)
                .build();

        return repository.save(claim);
    }

    // ---------------------------------------------------------
    // ✏ Editar reclamo
    // ---------------------------------------------------------
    @Transactional
    public Claim updateClaim(Long id, com.backend.cityfix.dto.ClaimEditRequest updatedClaim, Long userId) {

        Claim claim = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        if (!claim.getUsuario().getId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }

        checkVersion(claim, updatedClaim.getVersion());
        claim.setTitulo(updatedClaim.getTitulo());
        claim.setDescripcion(updatedClaim.getDescripcion());
        claim.setUbicacion(updatedClaim.getUbicacion());
        claim.setImagenUrl(updatedClaim.getImagenUrl());

        return repository.saveAndFlush(claim);
    }

    // ---------------------------------------------------------
    // 🗑 Eliminar reclamo
    // ---------------------------------------------------------
    @Transactional
    public void deleteOwned(Long id, Long userId, Long version) {
        Claim claim = findForDeletion(id);
        if (!claim.getUsuario().getId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        deleteClaim(claim, version);
    }

    @Transactional
    public void delete(Long id, Long version) {
        deleteClaim(findForDeletion(id), version);
    }

    private Claim findForDeletion(Long id) {
        return repository.findLockedById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private void deleteClaim(Claim claim, Long version) {
        Long id = claim.getId();
        checkVersion(claim, version);
        notificationRepository.deleteForClaim(id);
        likeRepository.deleteForClaim(id);
        commentRepository.deleteForClaim(id);
        claimHistoryRepository.deleteForClaim(id);
        repository.delete(claim);
    }

    // ---------------------------------------------------------
    // 🕓 Historial
    // ---------------------------------------------------------
    public List<ClaimHistory> getClaimHistory(Long claimId, int page, int size) {
        if (!repository.existsById(claimId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return claimHistoryRepository.findByClaimIdOrderByChangedAtDescIdDesc(claimId, com.backend.cityfix.config.PageLimits.page(page, size, Sort.unsorted()));
    }

    // ---------------------------------------------------------
    // 📰 FEED
    // ---------------------------------------------------------
    public Page<ClaimDTO> getFeedWithFilters(int page, int size, String estado, String categoria, String orden, Long userId) {
        Sort sort = switch (orden) {
            case "comentados" -> Sort.by("id").descending(); // Placeholder - necesita query personalizada
            case "likes" -> Sort.by("id").descending(); // Placeholder - necesita query personalizada  
            default -> Sort.by("fechaCreacion", "id").descending();
        };

        if ((estado != null && estado.length() > 50) || (categoria != null && categoria.length() > 100)) {
            throw new IllegalArgumentException();
        }
        Pageable pageable = com.backend.cityfix.config.PageLimits.page(page, size, sort);
        Page<Claim> claimsPage;

        if ((estado != null && !estado.isEmpty()) || (categoria != null && !categoria.isEmpty())) {
            claimsPage = repository.findByEstadoAndCategoria(estado, categoria, pageable);
        } else {
            claimsPage = repository.findAll(pageable);
        }

        return new PageImpl<>(toDtos(claimsPage.getContent(), userId), pageable, claimsPage.getTotalElements());
    }

    // ---------------------------------------------------------
    // ❤️ LIKE
    // ---------------------------------------------------------
    @Transactional
    public void toggleLike(Long claimId, Long userId) {

        User usuario = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        Claim reclamo = repository.findById(claimId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        Optional<Like> existing = likeRepository.findByUsuarioAndReclamo(usuario, reclamo);

        if (existing.isPresent()) {
            likeRepository.delete(existing.get());
        } else {
            Like like = new Like();
            like.setUsuario(usuario);
            like.setReclamo(reclamo);
            likeRepository.save(like);
            
            // Notificar al dueño del reclamo
            notificationService.notifyNewLike(usuario, reclamo);
        }
    }

    // ---------------------------------------------------------
    // 🔄 Mapper a DTO
    // ---------------------------------------------------------
    private List<ClaimDTO> toDtos(List<Claim> claims, Long userId) {
        if (claims.isEmpty()) {
            return List.of();
        }
        var ids = claims.stream().map(Claim::getId).toList();
        var likes = likeRepository.countsForClaims(ids).stream()
                .collect(Collectors.toMap(ClaimCount::getClaimId, ClaimCount::getTotal));
        var comments = commentRepository.countsForClaims(ids).stream()
                .collect(Collectors.toMap(ClaimCount::getClaimId, ClaimCount::getTotal));
        var liked = userId == null ? java.util.Set.<Long>of() : likeRepository.likedClaimIds(userId, ids);
        return claims.stream().map(claim -> toDto(claim, likes.getOrDefault(claim.getId(), 0L),
                comments.getOrDefault(claim.getId(), 0L), liked.contains(claim.getId()))).toList();
    }

    private ClaimDTO toDto(Claim c, long likes, long comments, boolean liked) {
        ClaimDTO dto = new ClaimDTO();

        dto.setId(c.getId());
        dto.setVersion(c.getVersion());
        dto.setTitulo(c.getTitulo());
        dto.setDescripcion(c.getDescripcion());
        dto.setUbicacion(c.getUbicacion());
        dto.setImagenUrl(c.getImagenUrl());

        if (c.getFechaCreacion() != null) {
            dto.setFechaCreacion(c.getFechaCreacion().atZone(ZoneId.systemDefault()).toInstant());
        }

        if (c.getUsuario() != null) {
            dto.setUsuarioId(c.getUsuario().getId());
            dto.setUsuarioNombre(c.getUsuario().getNombre());
        }

        if (c.getCategoria() != null) dto.setCategoria(c.getCategoria().getNombre());
        if (c.getEstado() != null) dto.setEstado(c.getEstado().getNombre());

        dto.setLikes(likes);
        dto.setComentarios(comments);
        dto.setLikedByUser(liked);
        return dto;
    }

    // ---------------------------------------------------------
    // 🔎 Filtrar reclamos
    // ---------------------------------------------------------
    public List<Claim> filterClaims(String estado, String categoria, String sortBy, String order, int page, int size) {
        if (!List.of("id", "titulo", "fechaCreacion", "estado.nombre", "categoria.nombre").contains(sortBy)) {
            throw new IllegalArgumentException();
        }
        Sort sort = Sort.by(order.equalsIgnoreCase("asc") ? Sort.Direction.ASC : Sort.Direction.DESC, sortBy);
        return repository.findByEstadoAndCategoria(estado, categoria, com.backend.cityfix.config.PageLimits.page(page, size, sort)).getContent();
    }

    // ---------------------------------------------------------
    // 📌 Reclamos del usuario
    // ---------------------------------------------------------
    public List<ClaimDTO> getMyClaimsDTO(Long userId, int page, int size) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        List<Claim> claims = repository.findByUsuario(user, com.backend.cityfix.config.PageLimits.page(page, size, Sort.by("id").descending()));

        return toDtos(claims, userId);
    }

    @Transactional
    public Claim updateStatusByName(Long id, String statusName, String description, Long userId, Long version) {

        String normalized = statusName.trim().replaceAll("\\s+", " ");

        Claim claim = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        checkVersion(claim, version);
        Status status = statusRepository.findByNombreIgnoreCase(normalized)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (claim.getEstado().getId().equals(status.getId())) {
            return claim;
        }

        claim.setEstado(status);
        repository.saveAndFlush(claim);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        ClaimHistory history = ClaimHistory.builder()
                .claim(claim)
                .status(status)
                .changedBy(user)
                .description(description)
                .build();

        claimHistoryRepository.save(history);

        notificationService.notifyClaimStatusChange(claim, status.getNombre());
        return claim;
    }
    
    // ---------------------------------------------------------
    // 📊 Estadísticas del feed
    // ---------------------------------------------------------
    private void checkVersion(Claim claim, Long version) {
        if (!claim.getVersion().equals(version)) {
            throw new ObjectOptimisticLockingFailureException(Claim.class, claim.getId());
        }
    }

    public Map<String, Long> getFeedStats() {
        Map<String, Long> stats = new HashMap<>();
        
        stats.put("totalClaims", repository.count());
        stats.put("totalUsers", userRepository.count());
        stats.put("totalComments", commentRepository.count());
        stats.put("totalLikes", likeRepository.count());
        return stats;
    }

}
