package site.viosmash.infra.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import site.viosmash.infra.dto.request.TicketCommentCreateRequest;
import site.viosmash.infra.dto.request.TicketCreateRequest;
import site.viosmash.infra.dto.request.TicketUpdateRequest;
import site.viosmash.infra.dto.response.CommonResult;
import site.viosmash.infra.service.TicketCommentService;
import site.viosmash.infra.service.TicketService;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/ticket")
public class TicketController {

    private final TicketService ticketService;

    private final TicketCommentService ticketCommentService;

    @PostMapping("/v1")
    public ResponseEntity<CommonResult<?>> create(@Valid @RequestBody TicketCreateRequest req) {
        ticketService.create(req);
        return ResponseEntity.ok(CommonResult.success(null));
    }

    @GetMapping("/v1")
    public ResponseEntity<CommonResult<?>> getList(@PageableDefault() Pageable pageable,
                                                   @RequestParam(required = false) String keyword,
                                                   @RequestParam(required = false) Integer ticketStatus,
                                                   @RequestParam(required = false) Integer category) {
        return ResponseEntity.ok(CommonResult.success(ticketService.getList(pageable, keyword, ticketStatus, category)));
    }

    @GetMapping("/v1/{id}")
    public CommonResult<?> getById(@PathVariable("id") String id) {
        return CommonResult.success(ticketService.getById(id));
    }

    @PutMapping("/v1/{id}")
    public ResponseEntity<CommonResult<?>> update(@PathVariable("id") String ticketId,
                                                  @RequestBody TicketUpdateRequest req) {
        ticketService.update(ticketId, req);
        return ResponseEntity.ok(CommonResult.success(null));
    }

    @DeleteMapping("/v1/{id}")
    public CommonResult<String> delete(@PathVariable("id") String ticketId) {
        ticketService.deleteById(ticketId);
        return CommonResult.success(ticketId);
    }

    // ==============================|| COMMENT ENDPOINTS ||============================== //

    @PostMapping("/v1/{ticketId}/comment")
    public ResponseEntity<CommonResult<?>> addComment(@PathVariable("ticketId") String ticketId,
                                                      @Valid @RequestBody TicketCommentCreateRequest req) {
        ticketCommentService.create(ticketId, req);
        return ResponseEntity.ok(CommonResult.success(null));
    }

    @GetMapping("/v1/{ticketId}/comment")
    public CommonResult<?> getComments(@PathVariable("ticketId") String ticketId) {
        return CommonResult.success(ticketCommentService.getByTicketId(ticketId));
    }
}
