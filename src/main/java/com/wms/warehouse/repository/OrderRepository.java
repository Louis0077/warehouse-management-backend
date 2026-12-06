
package com.wms.warehouse.repository;

import com.wms.warehouse.entity.CustomerOrder;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository
        extends JpaRepository<CustomerOrder, Long> {

}
