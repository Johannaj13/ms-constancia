package itch.tpw.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import itch.tpw.entity.ConfiguracionEvento;

@Repository
public interface ConfiguracionEventoRepository extends JpaRepository<ConfiguracionEvento, Long> {
}