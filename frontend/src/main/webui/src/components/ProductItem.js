import React from "react";
import { Popup } from 'semantic-ui-react'
import { BsFillInfoCircleFill } from "react-icons/bs";

const ProductItem = props => {
  const { product } = props;
  return (
    <div className=" column is-half">
      <div className="box">
        <div className="media">
          <div className="media-left">
            <figure className="image is-64x64">
              <img
                src="http://localhost:8080/logo192.png"
                alt={product.shortDesc}
              />
            </figure>
          </div>
            <div className="media-content">
                <b style={{textTransform: "capitalize"}}>
                    {product.name}{" "}
                    <span className="tag is-primary">${product.price}</span>
                    <span className="tag">
                         {product.stock > 0 ? (
                            <small>{product.stock + " Available"}</small>
                         ) : (
                            <small className="has-text-danger">Out Of Stock</small>
                        )}
                    </span>
                </b>

                <div>{product.type}</div>
                <div>{product.shortDesc}</div>

                <Popup content={product.description} trigger={<BsFillInfoCircleFill />} />
                    <div className="is-clearfix">
                        <button
                            className="button is-small is-outlined is-primary is-pulled-right"
                            onClick={() =>
                                props.addToCart({
                                    id: product.name,
                                    product,
                                    amount: 1
                                })
                            }
                            disabled={product.stock <= 0}
                        >
                            Add to Cart
                        </button>
                    </div>
                </div>
                    </div>
                    </div>
                    </div>
                    );
                };

                    export default ProductItem;