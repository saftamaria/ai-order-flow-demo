package eu.medusastudio.demo.logistics.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import eu.medusastudio.demo.logistics.model.CareProduct;

public interface CareProductRepository extends JpaRepository<CareProduct, String> {
}
