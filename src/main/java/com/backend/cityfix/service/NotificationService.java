package com.backend.cityfix.service;

import com.backend.cityfix.dto.NotificationDTO;
import com.backend.cityfix.model.*;
import com.backend.cityfix.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final ClaimRepository claimRepository;

    // Crear notificación genérica
    public void notifyUser(Long userId, Long claimId, String mensaje) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));

        Claim claim = claimRepository.findById(claimId)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));

        Notification notification = Notification.builder()
                .usuario(user)
                .reclamo(claim)
                .titulo("Notificación")
                .tipo(NotificationType.SISTEMA)
                .mensaje(mensaje)
                .leido(false)
                .fecha(LocalDateTime.now())
                .build();

        notificationRepository.save(notification);
    }





    // Notificar comentario (opcional)
    public void notifyNewComment(User user, Claim claim, String comentario) {
        Notification n = Notification.builder()
                .usuario(claim.getUsuario())
                .reclamo(claim)
                .titulo("Nuevo comentario")
                .mensaje(user.getNombre() + " comentó: " + comentario)
                .tipo(NotificationType.COMENTARIO)
                .fecha(LocalDateTime.now())
                .leido(false)
                .build();

        notificationRepository.save(n);
    }



    // Listado de notificaciones con DTO
    public List<NotificationDTO> getNotifications(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));

        return notificationRepository.findTop100ByUsuarioOrderByFechaDescIdDesc(user)
                .stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    // Listado paginado
    public Page<NotificationDTO> getNotificationsPaged(Long userId, Pageable pageable) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));

        Page<Notification> notifications = notificationRepository.findByUsuarioOrderByFechaDesc(user, pageable);
        
        return new PageImpl<>(
                notifications.stream().map(this::toDTO).collect(Collectors.toList()),
                pageable,
                notifications.getTotalElements()
        );
    }

    // Conteo de no leídas
    public Long getUnreadCount(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));

        return notificationRepository.countByUsuarioAndLeidoFalse(user);
    }

    // Marcar todas como leídas
    @org.springframework.transaction.annotation.Transactional
    public void markAsRead(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));

        notificationRepository.markAllAsRead(user.getId());
    }

    public void notifyClaimStatusChange(Claim claim, String nuevoEstado) {
        Notification n = Notification.builder()
                .usuario(claim.getUsuario())
                .reclamo(claim)
                .titulo("Estado actualizado")
                .mensaje("Tu reclamo #" + claim.getId() + " cambió a " + nuevoEstado)
                .tipo(NotificationType.ESTADO)
                .fecha(LocalDateTime.now())
                .leido(false)
                .build();

        notificationRepository.save(n);
    }


    public List<NotificationDTO> getUnreadNotifications(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));
        return notificationRepository.findTop100ByUsuarioAndLeidoFalseOrderByFechaDescIdDesc(user)
                .stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    public NotificationDTO getNotification(Long id, Long userId) {
        return toDTO(requireOwnedNotification(id, userId));
    }

    private Notification requireOwnedNotification(Long id, Long userId) {
        Notification n = notificationRepository.findById(id)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));

        if (!n.getUsuario().getId().equals(userId))
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND);

        return n;
    }

    @org.springframework.transaction.annotation.Transactional
    public void markOneAsRead(Long id, Long userId) {
        Notification n = requireOwnedNotification(id, userId);
        n.setLeido(true);
        notificationRepository.save(n);
    }

    @org.springframework.transaction.annotation.Transactional
    public void clearAll(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));
        notificationRepository.deleteByUsuario(user);
    }

    // Eliminar notificaciones antiguas (más de 30 días)
    @org.springframework.transaction.annotation.Transactional
    public void cleanOldNotifications() {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(30);
        notificationRepository.deleteByFechaBefore(cutoff);
    }

    // Notificar nuevo like
    public void notifyNewLike(User liker, Claim claim) {
        // No notificar si el usuario se da like a sí mismo
        if (liker.getId().equals(claim.getUsuario().getId())) return;

        Notification n = Notification.builder()
                .usuario(claim.getUsuario())
                .reclamo(claim)
                .titulo("Nuevo like")
                .mensaje(liker.getNombre() + " le dio like a tu reclamo: " + claim.getTitulo())
                .tipo(NotificationType.SISTEMA)
                .fecha(LocalDateTime.now())
                .leido(false)
                .build();

        notificationRepository.save(n);
    }

    // Convertir a DTO
    private NotificationDTO toDTO(Notification n) {
        return NotificationDTO.builder()
                .id(n.getId())
                .titulo(n.getTitulo())
                .mensaje(n.getMensaje())
                .tipo(n.getTipo())
                .leido(n.isLeido())
                .fecha(n.getFecha())
                .reclamoId(n.getReclamo() != null ? n.getReclamo().getId() : null)
                .reclamoTitulo(n.getReclamo() != null ? n.getReclamo().getTitulo() : null)
                .build();
    }

}
