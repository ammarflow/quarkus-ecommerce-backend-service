import React from "react";
import axios from 'axios';

const Order = props => {
  const { order } = props;
  return (
    <div className=" column is-full">
      <div className="box">
        <div className="media">
          <div className="media-left">
            <figure className="image is-64x64">
              <img
                className="is-rounded"
                src="http://localhost:8080/logo192.png"
                alt={order.orderId}
              />
            </figure>
          </div>
          <div className="media-content">
            <b style={{ textTransform: "capitalize" }}>
              {" Order Id "}{order.orderId} {" "}
              <span className="tag is-primary">Order Total Price ${order.totalPrice}</span>
            </b>
            {order.items && order.items.length ? (
                order.items.map((orderItem, index) => (
                    <div key={index}>
                      {" Order Item [ProductID: "}{orderItem.productId} {"], [ProductName: "}
                      <b style={{textTransform: "capitalize"}}>{orderItem.name}</b> {"], [Type: "} {orderItem.type} {"], [Quantity: "} {orderItem.quantity} {"], [Price per Item: "} {orderItem.price} {"]"}
                      <span className="tag">Line Total Price: {Math.round(((orderItem.price * orderItem.quantity)  + Number.EPSILON) * 100) / 100}</span>
                    </div>
              ))
              ): (
              <div className="column">
                 <span className="title has-text-grey-light">
                   No order items found!
                 </span>
               </div>
             )}
            <div className="is-clearfix">
              <button
                className="button is-small is-outlined is-primary   is-pulled-right"
                onClick={() => {
                  axios.delete(
                        'http://localhost:3001/orders',
                        { data: order }
                      )
                  }
                }
              >
                Cancel Order
              </button>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};

export default Order;