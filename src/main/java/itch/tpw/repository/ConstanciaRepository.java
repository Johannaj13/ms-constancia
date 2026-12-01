package itch.tpw.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import itch.tpw.entity.Constancia;

@Repository
public interface ConstanciaRepository extends JpaRepository<Constancia, Long> {

    List<Constancia> findByEstudiante(Long estudiante);

    List<Constancia> findByEvento(Long evento);

    Optional<Constancia> findByFolioUnico(String folioUnico);

    boolean existsByEstudianteAndEvento(Long estudiante, Long evento);

    List<Constancia> findByFechaEmisionBetween(LocalDateTime desde, LocalDateTime hasta);

    List<Constancia> findByFechaEmisionAfter(LocalDateTime desde);

    List<Constancia> findByFechaEmisionBefore(LocalDateTime hasta);
}