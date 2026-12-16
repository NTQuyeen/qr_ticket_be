package com.example.qrticket.service;

import com.example.qrticket.dto.event.EventResponse;
import com.example.qrticket.entity.Event;
import com.example.qrticket.entity.EventStatus;
import com.example.qrticket.entity.Favorite;
import com.example.qrticket.entity.User;
import com.example.qrticket.exception.EventNotFoundException;
import com.example.qrticket.repository.EventRepository;
import com.example.qrticket.repository.FavoriteRepository;
import com.example.qrticket.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class FavoriteService {

    private final FavoriteRepository favoriteRepository;
    private final EventRepository eventRepository;
    private final UserRepository userRepository;

    public FavoriteService(
            FavoriteRepository favoriteRepository,
            EventRepository eventRepository,
            UserRepository userRepository
    ) {
        this.favoriteRepository = favoriteRepository;
        this.eventRepository = eventRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<EventResponse> findMyFavorites(String email) {
        User user = getActiveUser(email);

        return favoriteRepository.findByUserIdOrderByCreatedAtDesc(user.getId())
                .stream()
                .map(Favorite::getEvent)
                .filter(event -> event.getStatus() == EventStatus.PUBLISHED)
                .map(EventResponse::fromEntity)
                .toList();
    }

    @Transactional
    public void addFavorite(String email, Long eventId) {
        User user = getActiveUser(email);

        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new EventNotFoundException(
                        "Event not found with id: " + eventId));

        if (event.getStatus() != EventStatus.PUBLISHED) {
            throw new EventNotFoundException("Event is not available");
        }

        // Nếu đã yêu thích rồi thì bỏ qua, không tạo trùng (Idempotent)
        if (favoriteRepository.existsByUserIdAndEventId(user.getId(), eventId)) {
            return;
        }

        Favorite favorite = new Favorite();
        favorite.setUser(user);
        favorite.setEvent(event);
        favorite.setCreatedAt(LocalDateTime.now());

        favoriteRepository.save(favorite);
    }

    @Transactional
    public void removeFavorite(String email, Long eventId) {
        User user = getActiveUser(email);

        favoriteRepository.deleteByUserIdAndEventId(user.getId(), eventId);
    }

    private User getActiveUser(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        if (!user.isActive()) {
            throw new AccessDeniedException("Your account is inactive");
        }

        return user;
    }
}