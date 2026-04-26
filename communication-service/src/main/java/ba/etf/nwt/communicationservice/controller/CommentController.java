package ba.etf.nwt.communicationservice.controller;

import ba.etf.nwt.communicationservice.dto.CommentResponseDto;
import ba.etf.nwt.communicationservice.entity.Comment;
import ba.etf.nwt.communicationservice.service.CommentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/comments")
public class CommentController {

    private final CommentService service;

    public CommentController(CommentService service) {
        this.service = service;
    }

    @GetMapping
    public List<CommentResponseDto> getAll() {
        return service.getAllComments();
    }

    @GetMapping("/{id}")
    public ResponseEntity<CommentResponseDto> getById(@PathVariable Long id) {
        try {
            return ResponseEntity.ok(service.getCommentById(id));
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @GetMapping("/by-user/{userId}")
    public ResponseEntity<List<CommentResponseDto>> getByAuthor(@PathVariable Long userId) {
        return ResponseEntity.ok(service.getCommentsByUser(userId));
    }

    @GetMapping("/by-project/{projectId}")
    public ResponseEntity<List<CommentResponseDto>> getByProject(@PathVariable Long projectId) {
        return ResponseEntity.ok(service.getCommentsByProjectId(projectId));
    }

    @PostMapping
    public ResponseEntity<CommentResponseDto> create(@Valid @RequestBody Comment comment) {
        CommentResponseDto created = service.addComment(comment);
        return new ResponseEntity<>(created, HttpStatus.CREATED);
    }

    @PutMapping("/{id}")
    public ResponseEntity<CommentResponseDto> update(@PathVariable Long id, @Valid @RequestBody Comment comment) {
        try {
            return ResponseEntity.ok(service.updateComment(id, comment));
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        try {
            service.deleteComment(id);
            return ResponseEntity.noContent().build();
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }
}