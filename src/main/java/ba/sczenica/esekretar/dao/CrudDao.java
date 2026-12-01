package ba.sczenica.esekretar.dao;

import java.util.List;
import java.util.Optional;

/** Zajednički CRUD interfejs DAO-a (UML D-03). */
public interface CrudDao<T, ID> {
    Optional<T> findById(ID id);
    List<T> findAll();
    ID insert(T entitet);
    void update(T entitet);
    void delete(ID id);
}
