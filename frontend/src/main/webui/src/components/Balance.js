import React from "react";
import withContext from "../withContext";
import {userService} from "./UserService";
import {Navigate} from "react-router-dom";

const Balance = props => {
    const {balance} = props.context;

    return !(userService.isAuthenticated() && userService.hasRole('webshopadmin')) ? (
        <Navigate to="/" />
    ) : (<>
            <div className="hero is-primary">
                <div className="hero-body container">
                    <h4 className="title">Webshop Balance is {balance.total} Credits</h4>
                </div>
            </div>
            <br/>
            <div className="container">
                <div className="column columns is-multiline">
                    {balance && balance.transactions && balance.transactions.length ? (balance.transactions.map((transaction, index) => (

                            <div className=" column is-full">
                                <div className="box">
                                    <div className="media">
                                        <div className="media-left">
                                            <figure className="image">
                                                <img
                                                    className="is-rounded"
                                                    src="http://localhost:8080/revenue.png"
                                                    alt={transaction.revenue}
                                                    width="60%"
                                                />
                                            </figure>
                                        </div>
                                        <div className="media-content">
                                            Received {transaction.revenue} Credits from Customer [{transaction.customerId}] for Order [{transaction.orderId}]
                                        </div>
                                    </div>
                                </div>
                            </div>))) : (<div className="column">
              <span className="title has-text-grey-light">
                No balance data found!
              </span>
                        </div>)}
                </div>
            </div>
        </>);
};

export default withContext(Balance);
