
package com.example.qrticket.service;

import com.example.qrticket.dto.booking.BookingItemRequest;
import com.example.qrticket.dto.booking.BookingItemResponse;
import com.example.qrticket.dto.booking.BookingRequest;
import com.example.qrticket.dto.booking.BookingResponse;
import com.example.qrticket.dto.payment.PaymentResponse;
import com.example.qrticket.entity.Booking;
import com.example.qrticket.entity.BookingItem;
import com.example.qrticket.entity.BookingStatus;
import com.example.qrticket.entity.Event;
import com.example.qrticket.entity.EventStatus;
import com.example.qrticket.entity.Payment;
import com.example.qrticket.entity.PaymentStatus;
import com.example.qrticket.entity.Ticket;
import com.example.qrticket.entity.TicketStatus;
import com.example.qrticket.entity.TicketType;
import com.example.qrticket.entity.User;
import com.example.qrticket.exception.TicketTypeNotFoundException;
import com.example.qrticket.repository.BookingItemRepository;
import com.example.qrticket.repository.BookingRepository;
import com.example.qrticket.repository.PaymentRepository;
import com.example.qrticket.repository.TicketRepository;
import com.example.qrticket.repository.TicketTypeRepository;
import com.example.qrticket.repository.UserRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.security.access.AccessDeniedException;
import java.util.Comparator;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class BookingService {

        private final BookingRepository bookingRepository;
        private final BookingItemRepository bookingItemRepository;
        private final TicketTypeRepository ticketTypeRepository;
        private final TicketRepository ticketRepository;
        private final UserRepository userRepository;
        private final PaymentRepository paymentRepository;
        private final long pendingTimeoutMinutes;

        @Autowired
        public BookingService(
                        BookingRepository bookingRepository,
                        BookingItemRepository bookingItemRepository,
                        TicketTypeRepository ticketTypeRepository,
                        TicketRepository ticketRepository,
                        UserRepository userRepository,
                        PaymentRepository paymentRepository,
                        @Value("${app.booking.pending-timeout-minutes:10}") long pendingTimeoutMinutes) {
                this.bookingRepository = bookingRepository;
                this.bookingItemRepository = bookingItemRepository;
                this.ticketTypeRepository = ticketTypeRepository;
                this.ticketRepository = ticketRepository;
                this.userRepository = userRepository;
                this.paymentRepository = paymentRepository;
                this.pendingTimeoutMinutes = pendingTimeoutMinutes > 0 ? pendingTimeoutMinutes : 10L;
        }

        /**
         * Tạo đơn đặt vé.
         */
        @Transactional
        public BookingResponse create(
                        String email,
                        BookingRequest request) {
                // 1. Kiểm tra người dùng
                User user = userRepository.findByEmail(email)
                                .orElseThrow(() -> new IllegalArgumentException(
                                                "User not found"));

                if (!user.isActive()) {
                        throw new IllegalArgumentException(
                                        "Your account is inactive");
                }

                // 2. Kiểm tra dữ liệu đầu vào
                if (request == null
                                || request.getItems() == null
                                || request.getItems().isEmpty()) {
                        throw new IllegalArgumentException(
                                        "Booking items cannot be empty");
                }

                // Không cho phép lặp loại vé trong cùng một request.
                Set<Long> ticketTypeIds = new HashSet<>();

                for (BookingItemRequest item : request.getItems()) {
                        if (item == null
                                        || item.getTicketTypeId() == null
                                        || item.getQuantity() == null) {
                                throw new IllegalArgumentException(
                                                "Ticket type ID and quantity are required");
                        }

                        if (item.getQuantity() < 1) {
                                throw new IllegalArgumentException(
                                                "Quantity must be at least 1");
                        }

                        if (!ticketTypeIds.add(item.getTicketTypeId())) {
                                throw new IllegalArgumentException(
                                                "Duplicate ticket type ID: "
                                                                + item.getTicketTypeId());
                        }
                }

                /*
                 * 3. Khóa các loại vé theo ID tăng dần.
                 * Việc khóa giúp giảm nguy cơ hai request đồng thời
                 * cùng bán vượt số lượng vé còn lại.
                 */
                List<Long> sortedIds = new ArrayList<>(ticketTypeIds);
                sortedIds.sort(Long::compareTo);

                Map<Long, TicketType> ticketTypes = new HashMap<>();

                for (Long ticketTypeId : sortedIds) {
                        TicketType ticketType = ticketTypeRepository
                                        .findByIdForUpdate(ticketTypeId)
                                        .orElseThrow(() -> new TicketTypeNotFoundException(
                                                        "Ticket type not found with id: "
                                                                        + ticketTypeId));

                        ticketTypes.put(ticketTypeId, ticketType);
                }

                LocalDateTime now = LocalDateTime.now();

                // 4. Kiểm tra sự kiện, thời gian bán và số lượng vé
                Long singleEventId = null;
                for (BookingItemRequest item : request.getItems()) {
                        TicketType ticketType = ticketTypes.get(item.getTicketTypeId());

                        Event event = ticketType.getEvent();

                        if (event == null) {
                                throw new IllegalArgumentException(
                                                "Ticket type does not belong to an event");
                        }

                        if (singleEventId == null) {
                                singleEventId = event.getId();
                        } else if (!singleEventId.equals(event.getId())) {
                                throw new IllegalArgumentException(
                                                "All tickets in a single booking must belong to the same event");
                        }

                        if (event.getStatus() != EventStatus.PUBLISHED) {
                                throw new IllegalArgumentException(
                                                "Event is not available for booking: "
                                                                + event.getTitle());
                        }

                        if (event.getStartTime() != null
                                        && !now.isBefore(event.getStartTime())) {
                                throw new IllegalArgumentException(
                                                "Booking is closed because the event has started: "
                                                                + event.getTitle());
                        }

                        if (ticketType.getSaleStart() != null
                                        && now.isBefore(ticketType.getSaleStart())) {
                                throw new IllegalArgumentException(
                                                "Ticket sales have not started for: "
                                                                + ticketType.getName());
                        }

                        if (ticketType.getSaleEnd() != null
                                        && now.isAfter(ticketType.getSaleEnd())) {
                                throw new IllegalArgumentException(
                                                "Ticket sales have ended for: "
                                                                + ticketType.getName());
                        }

                        int quantity = ticketType.getQuantity();
                        int soldQuantity = ticketType.getSoldQuantity();

                        if (quantity < 0 || soldQuantity < 0
                                        || soldQuantity > quantity) {
                                throw new IllegalStateException(
                                                "Invalid ticket inventory for: "
                                                                + ticketType.getName());
                        }

                        int availableQuantity = quantity - soldQuantity;

                        if (item.getQuantity() > availableQuantity) {
                                throw new IllegalArgumentException(
                                                "Not enough tickets available for: "
                                                                + ticketType.getName()
                                                                + ". Available: "
                                                                + availableQuantity);
                        }

                        if (ticketType.getPrice() == null
                                        || ticketType.getPrice().signum() < 0) {
                                throw new IllegalStateException(
                                                "Invalid ticket price for: "
                                                                + ticketType.getName());
                        }
                }

                // 5. Create booking (start PENDING; free bookings confirm immediately below)
                Booking booking = new Booking();
                booking.setUser(user);
                booking.setBookingCode(generateBookingCode());
                booking.setStatus(BookingStatus.PENDING);
                booking.setTotalAmount(BigDecimal.ZERO);
                booking.setBookedAt(now);
                booking.setUpdatedAt(now);

                booking = bookingRepository.save(booking);

                BigDecimal totalAmount = BigDecimal.ZERO;
                List<BookingItem> createdItems = new ArrayList<>();

                // 6. Create booking items and reserve ticket inventory
                for (BookingItemRequest item : request.getItems()) {
                        TicketType ticketType = ticketTypes.get(item.getTicketTypeId());

                        int requestedQuantity = item.getQuantity();

                        BigDecimal unitPrice = ticketType.getPrice();

                        BigDecimal subtotal = unitPrice.multiply(
                                        BigDecimal.valueOf(requestedQuantity));

                        BookingItem bookingItem = new BookingItem();
                        bookingItem.setBooking(booking);
                        bookingItem.setTicketType(ticketType);
                        bookingItem.setQuantity(requestedQuantity);
                        bookingItem.setUnitPrice(unitPrice);
                        bookingItem.setSubtotal(subtotal);

                        bookingItem = bookingItemRepository.save(bookingItem);
                        createdItems.add(bookingItem);

                        totalAmount = totalAmount.add(subtotal);

                        ticketType.setSoldQuantity(
                                        ticketType.getSoldQuantity() + requestedQuantity);
                        ticketType.setUpdatedAt(now);

                        ticketTypeRepository.save(ticketType);
                }

                booking.setTotalAmount(totalAmount);

                if (totalAmount.compareTo(BigDecimal.ZERO) == 0) {
                        // Free booking confirms immediately and generates QR tickets
                        booking.setStatus(BookingStatus.CONFIRMED);
                        booking.setExpiresAt(null);
                        generateTicketsForItems(createdItems, now);
                } else {
                        // Paid booking holds inventory in PENDING until VNPay completes
                        booking.setStatus(BookingStatus.PENDING);
                        booking.setExpiresAt(now.plusMinutes(pendingTimeoutMinutes));
                }

                booking.setUpdatedAt(LocalDateTime.now());
                bookingRepository.save(booking);

                return buildResponse(booking);
        }

        /**
         * Lấy danh sách booking của người đang đăng nhập.
         */
        @Transactional(readOnly = true)
        public List<BookingResponse> findMyBookings(String email) {
                User user = userRepository.findByEmail(email)
                                .orElseThrow(() -> new IllegalArgumentException(
                                                "User not found"));

                return bookingRepository.findByUserId(user.getId())
                                .stream()
                                .map(this::buildResponse)
                                .toList();
        }

        /**
         * Chỉ chủ sở hữu booking mới được xem chi tiết.
         */
        @Transactional(readOnly = true)
        public BookingResponse findMyBooking(
                        Long bookingId,
                        String email) {
                User user = userRepository.findByEmail(email)
                                .orElseThrow(() -> new IllegalArgumentException(
                                                "User not found"));

                Booking booking = bookingRepository.findById(bookingId)
                                .orElseThrow(() -> new IllegalArgumentException(
                                                "Booking not found with id: "
                                                                + bookingId));

                if (!booking.getUser().getId().equals(user.getId())) {
                        throw new org.springframework.security.access.AccessDeniedException(
                                        "You do not have permission to view this booking");
                }

                return buildResponse(booking);
        }

        /**
         * Generate QR tickets for all items of a booking (used for free bookings and after payment).
         */
        public void generateTicketsForBooking(Booking booking, LocalDateTime now) {
                List<BookingItem> items = bookingItemRepository.findByBookingId(booking.getId());
                generateTicketsForItems(items, now);
        }

        private void generateTicketsForItems(List<BookingItem> items, LocalDateTime now) {
                for (BookingItem bookingItem : items) {
                        for (int i = 0; i < bookingItem.getQuantity(); i++) {
                                Ticket ticket = new Ticket();
                                ticket.setBookingItem(bookingItem);
                                ticket.setTicketCode(generateTicketCode());
                                ticket.setQrToken(UUID.randomUUID().toString());
                                ticket.setStatus(TicketStatus.VALID);
                                ticket.setCreatedAt(now);
                                ticketRepository.save(ticket);
                        }
                }
        }

        /**
         * Restore reserved TicketType soldQuantity for a PENDING booking that is cancelled or expired.
         */
        public void releaseBookingInventory(Booking booking, LocalDateTime now) {
                List<BookingItem> items = bookingItemRepository.findByBookingId(booking.getId());
                if (items == null || items.isEmpty()) {
                        return;
                }

                List<Long> ticketTypeIds = items.stream()
                                .map(item -> item.getTicketType().getId())
                                .distinct()
                                .sorted(Comparator.naturalOrder())
                                .toList();

                Map<Long, TicketType> lockedTicketTypes = new HashMap<>();
                for (Long ticketTypeId : ticketTypeIds) {
                        ticketTypeRepository.findByIdForUpdate(ticketTypeId)
                                        .ifPresent(tt -> lockedTicketTypes.put(ticketTypeId, tt));
                }

                for (BookingItem item : items) {
                        TicketType ticketType = lockedTicketTypes.get(item.getTicketType().getId());
                        if (ticketType != null) {
                                int currentSold = ticketType.getSoldQuantity() != null
                                                ? ticketType.getSoldQuantity()
                                                : 0;
                                ticketType.setSoldQuantity(Math.max(0, currentSold - item.getQuantity()));
                                ticketType.setUpdatedAt(now);
                                ticketTypeRepository.save(ticketType);
                        }
                }
        }

        /**
         * Chuyển Booking entity thành response.
         */
        public BookingResponse buildResponse(Booking booking) {
                List<BookingItemResponse> itemResponses = new ArrayList<>();

                List<BookingItem> items = bookingItemRepository.findByBookingId(
                                booking.getId());

                for (BookingItem item : items) {
                        List<Ticket> tickets = ticketRepository.findByBookingItemId(
                                        item.getId());

                        itemResponses.add(
                                        BookingItemResponse.fromEntity(
                                                        item,
                                                        tickets));
                }

                PaymentResponse latestPayment = paymentRepository
                                .findTopByBookingIdOrderByCreatedAtDesc(booking.getId())
                                .map(PaymentResponse::fromEntity)
                                .orElse(null);

                return new BookingResponse(booking, itemResponses, latestPayment);
        }

        private String generateBookingCode() {
                return "BK-" + UUID.randomUUID()
                                .toString()
                                .replace("-", "")
                                .substring(0, 12)
                                .toUpperCase();
        }

        private String generateTicketCode() {
                return "TKT-" + UUID.randomUUID()
                                .toString()
                                .replace("-", "")
                                .substring(0, 16)
                                .toUpperCase();
        }

        @Transactional
        public void cancelBooking(Long bookingId, String email) {

                // 1. Tìm người dùng
                User user = userRepository.findByEmail(email)
                                .orElseThrow(() -> new IllegalArgumentException(
                                                "User not found"));

                if (!user.isActive()) {
                        throw new AccessDeniedException(
                                        "Account is inactive");
                }

                // 2. Khóa booking trước để tránh hủy trùng (double-restore) và tránh deadlock đảo thứ tự khóa
                Booking booking = bookingRepository.findByIdForUpdate(bookingId)
                                .orElseThrow(() -> new IllegalArgumentException(
                                                "Booking not found"));

                // 3. Chỉ chủ booking được hủy
                if (!booking.getUser().getId().equals(user.getId())) {
                        throw new AccessDeniedException(
                                        "You do not have permission to cancel this booking");
                }

                // 4. Kiểm tra trạng thái booking
                if (booking.getStatus() == BookingStatus.CANCELLED) {
                        throw new IllegalStateException(
                                        "Booking has already been cancelled");
                }

                if (booking.getStatus() != BookingStatus.CONFIRMED) {
                        throw new IllegalStateException(
                                        "Only confirmed bookings can be cancelled");
                }

                // 5. Lấy danh sách booking item
                List<BookingItem> items = bookingItemRepository
                                .findByBookingId(bookingId);

                if (items == null || items.isEmpty()) {
                        throw new IllegalStateException(
                                        "Booking does not contain any items");
                }

                // 6. Kiểm tra điều kiện hủy trước ít nhất 24 tiếng
                LocalDateTime now = LocalDateTime.now();
                LocalDateTime cancellationDeadline = now.plusHours(24);

                for (BookingItem item : items) {

                        Event event = item.getTicketType().getEvent();

                        if (event == null || event.getStartTime() == null) {
                                throw new IllegalStateException(
                                                "Cannot determine event start time for this booking");
                        }

                        /*
                         * Nếu thời điểm hiện tại + 24 tiếng vượt quá giờ bắt đầu
                         * sự kiện thì không được hủy.
                         *
                         * Đúng 24 tiếng vẫn được hủy.
                         */
                        if (cancellationDeadline.isAfter(event.getStartTime())) {
                                throw new IllegalStateException(
                                                "Booking can only be cancelled at least 24 hours before the event starts: "
                                                                + event.getTitle());
                        }
                }

                // 7. Khóa các loại vé theo ID tăng dần
                // Giảm nguy cơ xung đột khi nhiều người cùng đặt/hủy vé.
                List<Long> ticketTypeIds = items.stream()
                                .map(item -> item.getTicketType().getId())
                                .distinct()
                                .sorted(Comparator.naturalOrder())
                                .toList();

                Map<Long, TicketType> lockedTicketTypes = new HashMap<>();

                for (Long ticketTypeId : ticketTypeIds) {

                        TicketType ticketType = ticketTypeRepository
                                        .findByIdForUpdate(ticketTypeId)
                                        .orElseThrow(() -> new IllegalStateException(
                                                        "Ticket type not found: " + ticketTypeId));

                        lockedTicketTypes.put(ticketTypeId, ticketType);
                }

                // 8. Kiểm tra toàn bộ vé trước khi thay đổi dữ liệu
                List<Ticket> allTickets = new ArrayList<>();

                for (BookingItem item : items) {

                        List<Ticket> tickets = ticketRepository
                                        .findByBookingItemId(item.getId());

                        if (tickets == null || tickets.size() != item.getQuantity()) {
                                throw new IllegalStateException(
                                                "Ticket quantity does not match booking item");
                        }

                        // Không cho hủy nếu đã có vé được sử dụng
                        if (tickets.stream().anyMatch(
                                        ticket -> ticket.getStatus() == TicketStatus.USED)) {

                                throw new IllegalStateException(
                                                "Cannot cancel booking because a ticket has already been used");
                        }

                        // Không cho hủy nếu vé đã bị hủy trước đó
                        if (tickets.stream().anyMatch(
                                        ticket -> ticket.getStatus() == TicketStatus.CANCELLED)) {

                                throw new IllegalStateException(
                                                "Booking contains an already cancelled ticket");
                        }

                        // Chỉ vé VALID mới được phép hủy
                        if (tickets.stream().anyMatch(
                                        ticket -> ticket.getStatus() != TicketStatus.VALID)) {

                                throw new IllegalStateException(
                                                "Booking contains an invalid ticket status");
                        }

                        allTickets.addAll(tickets);
                }

                // 9. Kiểm tra số lượng vé đã bán trước khi hoàn kho
                for (BookingItem item : items) {

                        TicketType ticketType = lockedTicketTypes.get(
                                        item.getTicketType().getId());

                        if (ticketType.getSoldQuantity() < item.getQuantity()) {
                                throw new IllegalStateException(
                                                "Invalid sold quantity for ticket type: "
                                                                + ticketType.getName());
                        }
                }

                // 10. Hủy toàn bộ vé
                for (Ticket ticket : allTickets) {
                        ticket.setStatus(TicketStatus.CANCELLED);
                }

                ticketRepository.saveAll(allTickets);

                // 11. Hoàn lại số lượng vé
                LocalDateTime updatedAt = LocalDateTime.now();

                for (BookingItem item : items) {

                        TicketType ticketType = lockedTicketTypes.get(
                                        item.getTicketType().getId());

                        ticketType.setSoldQuantity(
                                        ticketType.getSoldQuantity() - item.getQuantity());

                        ticketType.setUpdatedAt(updatedAt);

                        ticketTypeRepository.save(ticketType);
                }

                // 12. Đánh dấu hoàn tiền nếu đơn đã có giao dịch thanh toán thành công
                List<Payment> paidPayments = paymentRepository.findByBookingIdAndStatus(
                                booking.getId(),
                                PaymentStatus.PAID);
                if (!paidPayments.isEmpty()) {
                        for (Payment paidPayment : paidPayments) {
                                paidPayment.setStatus(PaymentStatus.REFUND_PENDING);
                                paidPayment.setFailureReason("Booking cancelled by participant (pending refund)");
                                paidPayment.setUpdatedAt(updatedAt);
                        }
                        paymentRepository.saveAll(paidPayments);
                }

                // 13. Cập nhật trạng thái booking
                booking.setStatus(BookingStatus.CANCELLED);
                booking.setUpdatedAt(updatedAt);

                bookingRepository.save(booking);
        }
}
