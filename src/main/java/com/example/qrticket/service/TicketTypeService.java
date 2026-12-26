package com.example.qrticket.service;

import com.example.qrticket.dto.tickettype.TicketTypeRequest;
import com.example.qrticket.entity.Event;
import com.example.qrticket.entity.EventStatus;
import com.example.qrticket.entity.Role;
import com.example.qrticket.entity.TicketType;
import com.example.qrticket.entity.User;
import com.example.qrticket.exception.EventNotFoundException;
import com.example.qrticket.exception.TicketTypeNotFoundException;
import com.example.qrticket.repository.EventRepository;
import com.example.qrticket.repository.TicketTypeRepository;
import com.example.qrticket.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class TicketTypeService {

        private final TicketTypeRepository ticketTypeRepository;
        private final EventRepository eventRepository;
        private final UserRepository userRepository;

        public TicketTypeService(
                        TicketTypeRepository ticketTypeRepository,
                        EventRepository eventRepository,
                        UserRepository userRepository) {
                this.ticketTypeRepository = ticketTypeRepository;
                this.eventRepository = eventRepository;
                this.userRepository = userRepository;
        }

        public TicketType create(
                        Long eventId,
                        String organizerEmail,
                        TicketTypeRequest request) {

                User organizer = getOrganizer(organizerEmail);

                Event event = getEvent(eventId);

                checkOwnership(event, organizer);
                ensureDraft(event);

                validateSaleTime(
                                request.getSaleStart(),
                                request.getSaleEnd());

                if (ticketTypeRepository
                                .findByEventIdAndName(
                                                eventId,
                                                request.getName())
                                .stream()
                                .findAny()
                                .isPresent()) {

                        throw new IllegalArgumentException(
                                        "Ticket type with this name already exists for this event");
                }

                TicketType ticketType = new TicketType();

                ticketType.setEvent(event);

                ticketType.setName(request.getName());
                ticketType.setDescription(request.getDescription());

                ticketType.setPrice(request.getPrice());
                ticketType.setQuantity(request.getQuantity());

                ticketType.setSoldQuantity(0);

                ticketType.setSaleStart(request.getSaleStart());
                ticketType.setSaleEnd(request.getSaleEnd());

                LocalDateTime now = LocalDateTime.now();

                ticketType.setCreatedAt(now);
                ticketType.setUpdatedAt(now);

                return ticketTypeRepository.save(ticketType);
        }

        public List<TicketType> findByEvent(
                        Long eventId,
                        String organizerEmail) {

                User organizer = getOrganizer(organizerEmail);

                Event event = getEvent(eventId);

                checkOwnership(event, organizer);

                return ticketTypeRepository.findByEventId(eventId);
        }

        public TicketType findById(
                        Long eventId,
                        Long ticketTypeId,
                        String organizerEmail) {

                User organizer = getOrganizer(organizerEmail);

                Event event = getEvent(eventId);

                checkOwnership(event, organizer);

                TicketType ticketType = ticketTypeRepository.findById(ticketTypeId)
                                .orElseThrow(() -> new TicketTypeNotFoundException(
                                                "Ticket type not found with id: "
                                                                + ticketTypeId));

                if (!ticketType.getEvent().getId().equals(eventId)) {
                        throw new TicketTypeNotFoundException(
                                        "Ticket type does not belong to this event");
                }

                return ticketType;
        }

        public TicketType update(
                        Long eventId,
                        Long ticketTypeId,
                        String organizerEmail,
                        TicketTypeRequest request) {

                TicketType ticketType = findById(
                                eventId,
                                ticketTypeId,
                                organizerEmail);
                ensureDraft(ticketType.getEvent());

                validateSaleTime(
                                request.getSaleStart(),
                                request.getSaleEnd());

                if (request.getQuantity() < ticketType.getSoldQuantity()) {

                        throw new IllegalArgumentException(
                                        "Quantity cannot be less than sold quantity");
                }

                if (!ticketType.getName().equalsIgnoreCase(request.getName())
                                && ticketTypeRepository
                                                .findByEventIdAndName(eventId, request.getName())
                                                .stream()
                                                .anyMatch(other -> !other.getId().equals(ticketTypeId))) {
                        throw new IllegalArgumentException(
                                        "Ticket type with this name already exists for this event");
                }

                ticketType.setName(request.getName());
                ticketType.setDescription(request.getDescription());

                ticketType.setPrice(request.getPrice());
                ticketType.setQuantity(request.getQuantity());

                ticketType.setSaleStart(request.getSaleStart());
                ticketType.setSaleEnd(request.getSaleEnd());

                ticketType.setUpdatedAt(LocalDateTime.now());

                return ticketTypeRepository.save(ticketType);
        }

        public void delete(
                        Long eventId,
                        Long ticketTypeId,
                        String organizerEmail) {

                TicketType ticketType = findById(
                                eventId,
                                ticketTypeId,
                                organizerEmail);
                ensureDraft(ticketType.getEvent());

                if (ticketType.getSoldQuantity() > 0) {
                        throw new IllegalArgumentException(
                                        "Cannot delete a ticket type that already has sold tickets");
                }

                ticketTypeRepository.delete(ticketType);
        }

        private User getOrganizer(String email) {

                User user = userRepository.findByEmail(email)
                                .orElseThrow(() -> new IllegalArgumentException("User not found"));

                if (!user.isActive()) {
                        throw new AccessDeniedException("Your account is inactive");
                }

                if (user.getRole() != Role.ORGANIZER) {
                        throw new AccessDeniedException(
                                        "Only ORGANIZER can manage ticket types");
                }

                return user;
        }

        private Event getEvent(Long eventId) {

                return eventRepository.findById(eventId)
                                .orElseThrow(() -> new EventNotFoundException(
                                                "Event not found with id: " + eventId));
        }

        private void checkOwnership(
                        Event event,
                        User organizer) {

                if (!event.getOrganizer().getId()
                                .equals(organizer.getId())) {

                        throw new AccessDeniedException(
                                        "You do not have permission to manage this event");
                }
        }

        private void validateSaleTime(
                        LocalDateTime saleStart,
                        LocalDateTime saleEnd) {

                if (saleStart != null
                                && saleEnd != null
                                && !saleEnd.isAfter(saleStart)) {

                        throw new IllegalArgumentException(
                                        "Sale end must be after sale start");
                }
        }

        private void ensureDraft(Event event) {
                if (event.getStatus() != EventStatus.DRAFT) {
                        throw new IllegalStateException(
                                        "Ticket types can only be managed when event is DRAFT");
                }
        }
}