package com.tungnx.hobbystore.service;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.tungnx.hobbystore.entity.Order;
import com.tungnx.hobbystore.entity.OrderItem;
import com.tungnx.hobbystore.entity.PreorderBatch;
import com.tungnx.hobbystore.entity.Product;
import com.tungnx.hobbystore.enums.OrderStatus;
import com.tungnx.hobbystore.exception.BadRequestException;
import com.tungnx.hobbystore.exception.NotFoundException;
import com.tungnx.hobbystore.repository.OrderRepository;
import com.tungnx.hobbystore.repository.PreorderBatchRepository;
import com.tungnx.hobbystore.repository.PreorderBatchRepository.BatchAllocation;
import com.tungnx.hobbystore.repository.ProductRepository;

@Service
public class PreorderBatchService {
    private static final Set<OrderStatus> CLOSED_FOR_ASSIGNMENT = EnumSet.of(
            OrderStatus.CANCELLED, OrderStatus.COMPLETED, OrderStatus.SHIPPING_USER, OrderStatus.DELIVERY_REFUSED);

    private final PreorderBatchRepository batches;
    private final ProductRepository products;
    private final OrderRepository orders;

    public PreorderBatchService(PreorderBatchRepository batches, ProductRepository products, OrderRepository orders) {
        this.batches = batches;
        this.products = products;
        this.orders = orders;
    }

    @Transactional(readOnly = true)
    public Page<BatchDetails> list(String sku, Pageable pageable) {
        Page<PreorderBatch> page = sku.isBlank() ? batches.findAll(pageable)
                : batches.findByProductSkuIgnoreCase(sku.strip(), pageable);
        Map<Long, Long> allocations = allocationsFor(page.getContent());
        return page.map(batch -> details(batch, allocations.getOrDefault(batch.getId(), 0L)));
    }

    @Transactional(readOnly = true)
    public List<BatchDetails> listForProduct(Long productId) {
        List<PreorderBatch> found = batches.findByProductIdOrderByExpectedOnAscIdAsc(productId);
        Map<Long, Long> allocations = allocationsFor(found);
        return found.stream().map(batch -> details(batch, allocations.getOrDefault(batch.getId(), 0L))).toList();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public BatchDetails create(String sku, BatchData data) {
        Product product = products.findBySkuIgnoreCase(sku.strip())
                .orElseThrow(() -> new NotFoundException("Không tìm thấy sản phẩm theo SKU"));
        if (Boolean.TRUE.equals(product.getIsDeleted()) || !product.acceptsPreorders()) {
            throw new BadRequestException("Chỉ tạo đợt cho sản phẩm đang cho đặt trước");
        }
        String code = normalizeCode(data.code());
        if (batches.existsByProductIdAndCode(product.getId(), code)) {
            throw new BadRequestException("Mã đợt đã tồn tại cho sản phẩm này");
        }
        PreorderBatch batch = batches.save(new PreorderBatch(product, code, data.expectedOn(), data.arrivedOn(), data.quantity()));
        return details(batch, 0);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public BatchDetails update(Long id, BatchData data) {
        PreorderBatch batch = lockBatch(id);
        long assigned = assignedQuantity(batch);
        if (data.quantity() < assigned) {
            throw new BadRequestException("Số lượng của đợt không được thấp hơn số đã gán vào đơn");
        }
        String code = normalizeCode(data.code());
        if (batches.existsByProductIdAndCodeAndIdNot(batch.getProduct().getId(), code, id)) {
            throw new BadRequestException("Mã đợt đã tồn tại cho sản phẩm này");
        }
        batch.update(code, data.expectedOn(), data.arrivedOn(), data.quantity());
        return details(batch, assigned);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void assign(Long orderId, Long itemId, Long batchId) {
        Order order = orders.findByIdForUpdate(orderId).orElseThrow(() -> new NotFoundException("Không tìm thấy đơn hàng"));
        OrderItem item = order.getItems().stream().filter(line -> line.getId().equals(itemId)).findFirst()
                .orElseThrow(() -> new NotFoundException("Không tìm thấy sản phẩm trong đơn hàng"));
        if (CLOSED_FOR_ASSIGNMENT.contains(order.getStatus())) {
            throw new BadRequestException("Đơn đã gửi giao hoặc đã kết thúc, không thể đổi đợt");
        }
        if (batchId == null) {
            item.setPreorderBatch(null);
            return;
        }
        if (!item.tracksPreorder()) throw new BadRequestException("Dòng sản phẩm này không phải hàng đặt trước");

        // Serialize increases in allocation and edits to capacity on the target batch.
        PreorderBatch batch = lockBatch(batchId);
        if (item.getProduct() == null || !batch.getProduct().getId().equals(item.getProduct().getId())) {
            throw new BadRequestException("Đợt nhập không thuộc sản phẩm của dòng đơn này");
        }
        if (item.getPreorderBatch() != null && batchId.equals(item.getPreorderBatch().getId())) return;
        if (assignedQuantity(batch) + item.getQuantity() > batch.getQuantity()) {
            throw new BadRequestException("Đợt không còn đủ số lượng để gán dòng sản phẩm này");
        }
        item.setPreorderBatch(batch);
    }

    private PreorderBatch lockBatch(Long id) {
        return batches.findByIdForUpdate(id).orElseThrow(() -> new NotFoundException("Không tìm thấy đợt hàng đặt trước"));
    }

    private long assignedQuantity(PreorderBatch batch) {
        return allocationsFor(List.of(batch)).getOrDefault(batch.getId(), 0L);
    }

    private Map<Long, Long> allocationsFor(List<PreorderBatch> found) {
        if (found.isEmpty()) return Map.of();
        return batches.findAllocations(found.stream().map(PreorderBatch::getId).toList()).stream()
                .collect(Collectors.toMap(BatchAllocation::getBatchId, BatchAllocation::getAssigned));
    }

    private String normalizeCode(String code) {
        String normalized = code.strip().toUpperCase(Locale.ROOT);
        if (normalized.length() > 60) throw new BadRequestException("Mã đợt tối đa 60 ký tự");
        return normalized;
    }

    private BatchDetails details(PreorderBatch batch, long assigned) {
        return new BatchDetails(batch.getId(), batch.getProduct().getId(), batch.getProduct().getSku(),
                batch.getCode(), batch.getExpectedOn(), batch.getArrivedOn(), batch.getQuantity(), assigned);
    }

    public record BatchData(String code, LocalDate expectedOn, LocalDate arrivedOn, int quantity) {
    }

    public record BatchDetails(Long id, Long productId, String sku, String code, LocalDate expectedOn,
            LocalDate arrivedOn, int quantity, long assigned) {
    }
}
