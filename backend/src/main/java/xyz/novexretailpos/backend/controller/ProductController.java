package xyz.novexretailpos.backend.controller;

import xyz.novexretailpos.backend.dto.ProductRequest;
import xyz.novexretailpos.backend.entity.Business;
import xyz.novexretailpos.backend.entity.Product;
import xyz.novexretailpos.backend.service.BusinessAccessService;
import xyz.novexretailpos.backend.service.ProductService;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;
    private final BusinessAccessService businessAccessService;

    public ProductController(
            ProductService productService,
            BusinessAccessService businessAccessService
    ) {
        this.productService = productService;
        this.businessAccessService = businessAccessService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Product createProduct(
            @RequestHeader(value = "X-Business-Id", required = false) Long businessIdHeader,
            @RequestBody ProductRequest request) {
        Business business = businessAccessService.resolveCurrentBusiness(businessIdHeader);
        return productService.createProduct(business, request);
    }

    @GetMapping
    public List<Product> getAllProducts(
            @RequestHeader(value = "X-Business-Id", required = false) Long businessIdHeader) {
        Business business = businessAccessService.resolveCurrentBusiness(businessIdHeader);
        return productService.getAllProducts(business);
    }

    @GetMapping("/{id}")
    public Product getProductById(
            @PathVariable Long id,
            @RequestHeader(value = "X-Business-Id", required = false) Long businessIdHeader) {
        Business business = businessAccessService.resolveCurrentBusiness(businessIdHeader);
        return productService.getProductById(business, id);
    }

    @PutMapping("/{id}")
    public Product updateProduct(
            @PathVariable Long id,
            @RequestHeader(value = "X-Business-Id", required = false) Long businessIdHeader,
            @RequestBody ProductRequest request) {
        Business business = businessAccessService.resolveCurrentBusiness(businessIdHeader);
        return productService.updateProduct(business, id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProduct(
            @PathVariable Long id,
            @RequestHeader(value = "X-Business-Id", required = false) Long businessIdHeader) {
        Business business = businessAccessService.resolveCurrentBusiness(businessIdHeader);
        productService.deleteProduct(business, id);
    }
}
