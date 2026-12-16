
package com.example.qrticket.service;

import com.example.qrticket.dto.event.EventRequest;
import com.example.qrticket.entity.Event;
import com.example.qrticket.entity.EventCategory;
import com.example.qrticket.entity.EventStatus;
import com.example.qrticket.entity.Role;
import com.example.qrticket.entity.TicketType;
import com.example.qrticket.entity.User;
import com.example.qrticket.exception.CategoryNotFoundException;
import com.example.qrticket.exception.EventNotFoundException;
import com.example.qrticket.repository.EventCategoryRepository;
import com.example.qrticket.repository.EventRepository;
import com.example.qrticket.repository.TicketTypeRepository;
import com.example.qrticket.repository.UserRepository;

import jakarta.transaction.Transactional;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class EventService {

        private final EventRepository eventRepository;
        private final EventCategoryRepository categoryRepository;
        private final TicketTypeRepository ticketTypeRepository;
        private final UserRepository userRepository;

        public EventService(
                        EventRepository eventRepository,
                        EventCategoryRepository categoryRepository,
                        TicketTypeRepository ticketTypeRepository,
                        UserRepository userRepository) {
                this.eventRepository = eventRepository;
                this.categoryRepository = categoryRepository;
                this.ticketTypeRepository = ticketTypeRepository;
                this.userRepository = userRepository;
        }

        /**
         * Organizer tạo sự kiện mới.
         * Sự kiện mới luôn bắt đầu ở trạng thái DRAFT.
         */
        public Event create(
                        String organizerEmail,
                        EventRequest request) {
                User organizer = getOrganizer(organizerEmail);

                EventCategory category = categoryRepository.findById(request.getCategoryId())
                                .orElseThrow(() -> new CategoryNotFoundException(
                                                "Category not found with id: "
                                                                + request.getCategoryId()));

                validateTime(
                                request.getStartTime(),
                                request.getEndTime());

                Event event = new Event();

                event.setOrganizer(organizer);
                event.setCategory(category);

                event.setTitle(request.getTitle());
                event.setDescription(request.getDescription());
                event.setLocation(request.getLocation());

                event.setStartTime(request.getStartTime());
                event.setEndTime(request.getEndTime());

                event.setImageUrl(request.getImageUrl());
                event.setStatus(EventStatus.DRAFT);

                LocalDateTime now = LocalDateTime.now();

                event.setCreatedAt(now);
                event.setUpdatedAt(now);

                return eventRepository.save(event);
        }

        /**
         * Lấy danh sách sự kiện do Organizer hiện tại tạo.
         */
        public List<Event> findMyEvents(String organizerEmail) {
                User organizer = getOrganizer(organizerEmail);

                return eventRepository.findByOrganizerId(
                                organizer.getId());
        }

        /**
         * Lấy chi tiết sự kiện và kiểm tra quyền sở hữu.
         */
        public Event findMyEvent(
                        Long eventId,
                        String organizerEmail) {
                User organizer = getOrganizer(organizerEmail);

                Event event = eventRepository.findById(eventId)
                                .orElseThrow(() -> new EventNotFoundException(
                                                "Event not found with id: " + eventId));

                checkOwnership(event, organizer);

                return event;
        }

        /**
         * Chỉ cho phép cập nhật sự kiện ở trạng thái DRAFT.
         */
        public Event update(
                        Long eventId,
                        String organizerEmail,
                        EventRequest request) {
                Event event = findMyEvent(
                                eventId,
                                organizerEmail);

                if (event.getStatus() != EventStatus.DRAFT) {
                        throw new IllegalStateException(
                                        "Only DRAFT events can be updated");
                }

                EventCategory category = categoryRepository.findById(request.getCategoryId())
                                .orElseThrow(() -> new CategoryNotFoundException(
                                                "Category not found with id: "
                                                                + request.getCategoryId()));

                validateTime(
                                request.getStartTime(),
                                request.getEndTime());

                event.setCategory(category);

                event.setTitle(request.getTitle());
                event.setDescription(request.getDescription());
                event.setLocation(request.getLocation());

                event.setStartTime(request.getStartTime());
                event.setEndTime(request.getEndTime());

                event.setImageUrl(request.getImageUrl());
                event.setUpdatedAt(LocalDateTime.now());

                return eventRepository.save(event);
        }

        /**
         * Chỉ xóa sự kiện DRAFT chưa có loại vé.
         * Organizer phải xóa các loại vé trước khi xóa sự kiện.
         */
        @Transactional
        public void delete(
                        Long eventId,
                        String organizerEmail) {
                Event event = findMyEvent(
                                eventId,
                                organizerEmail);

                if (event.getStatus() != EventStatus.DRAFT) {
                        throw new IllegalStateException(
                                        "Only DRAFT events can be deleted");
                }

                List<TicketType> ticketTypes = ticketTypeRepository.findByEventId(eventId);

                // Tự động xóa toàn bộ các loại vé chưa bán của sự kiện DRAFT này
                if (!ticketTypes.isEmpty()) {
                        ticketTypeRepository.deleteAll(ticketTypes);
                }

                eventRepository.delete(event);
        }

        /**
         * Chỉ công bố sự kiện DRAFT.
         * Sự kiện phải có ít nhất một loại vé và chưa kết thúc.
         */
        public Event publish(
                        Long eventId,
                        String organizerEmail) {
                Event event = findMyEvent(
                                eventId,
                                organizerEmail);

                if (event.getStatus() != EventStatus.DRAFT) {
                        throw new IllegalStateException(
                                        "Only DRAFT events can be published");
                }

                if (!event.getEndTime().isAfter(LocalDateTime.now())) {
                        throw new IllegalStateException(
                                        "Cannot publish an event that has already ended");
                }

                List<TicketType> ticketTypes = ticketTypeRepository.findByEventId(eventId);

                if (ticketTypes.isEmpty()) {
                        throw new IllegalStateException(
                                        "Cannot publish an event without ticket types");
                }

                event.setStatus(EventStatus.PUBLISHED);
                event.setUpdatedAt(LocalDateTime.now());

                return eventRepository.save(event);
        }

        /**
         * Chỉ cho phép hủy sự kiện đang PUBLISHED.
         */
        public Event cancel(
                        Long eventId,
                        String organizerEmail) {
                Event event = findMyEvent(
                                eventId,
                                organizerEmail);

                if (event.getStatus() != EventStatus.PUBLISHED) {
                        throw new IllegalStateException(
                                        "Only PUBLISHED events can be cancelled");
                }

                event.setStatus(EventStatus.CANCELLED);
                event.setUpdatedAt(LocalDateTime.now());

                return eventRepository.save(event);
        }

        /**
         * Lấy tài khoản Organizer từ email đăng nhập.
         */
        private User getOrganizer(String email) {
                User user = userRepository.findByEmail(email)
                                .orElseThrow(() -> new IllegalArgumentException("User not found"));

                if (user.getRole() != Role.ORGANIZER) {
                        throw new AccessDeniedException(
                                        "Only ORGANIZER can manage events");
                }

                return user;
        }

        /**
         * Đảm bảo Organizer chỉ thao tác trên sự kiện của chính mình.
         */
        private void checkOwnership(
                        Event event,
                        User organizer) {
                if (!event.getOrganizer().getId()
                                .equals(organizer.getId())) {

                        throw new AccessDeniedException(
                                        "You do not have permission to access this event");
                }
        }

        /**
         * Thời điểm kết thúc phải sau thời điểm bắt đầu.
         */
        private void validateTime(
                        LocalDateTime startTime,
                        LocalDateTime endTime) {
                if (!endTime.isAfter(startTime)) {
                        throw new IllegalArgumentException(
                                        "End time must be after start time");
                }
        }
}
