import axios from 'axios';
import React, { Component } from "react";
import { Navigate } from "react-router-dom";
import withContext from "../withContext";

class Login extends Component {
  constructor(props) {
    super(props);
    this.state = {
      username: "",
      password: ""
    };
  }

  handleChange = e => this.setState({ [e.target.name]: e.target.value, error: "", success: "" });

  login = (e) => {
    e.preventDefault();

    const { username, password } = this.state;
    if (!username || !password) {
      return this.setState({ error: "Fill all fields!" });
    }
    this.props.context.login(username, password)
      .then((loggedIn) => {
        if (!loggedIn) {
          this.setState({ error: "Invalid Credentails" });
        }
      })
  };

  register = (e) => {
      e.preventDefault();

      const { username, password } = this.state;
      if (!username || !password) {
        return this.setState({ error: "Fill all fields!" });
      }

      const email = username

      axios.post(
       'http://localhost:3001/register',
       { email, password },
      ).then(response => {
           // Handle response
            if(response.status === 204 || response.status === 200) {
                //this.setState({ error: null });
                this.setState({ error: null, success: "Registration successful" });
             } else {
                //this.setState({ success: null });
                this.setState({ success: null, error: "Could not register user" });
             }
       }).catch((res) => {
        console.log("Exception " + res)
        return this.setState({ error: "Could not register user" });
      });

    };

  render() {
    return !this.props.context.user ? (
      <>
        <div className="hero is-primary ">
          <div className="hero-body container">
            <h4 className="title">Login</h4>
          </div>
        </div>
        <br />
        <br />
        <form onSubmit={this.login}>
          <div className="columns is-mobile is-centered">
            <div className="column is-one-third">
              <div className="field">
                <label className="label">Email: </label>
                <input
                  className="input"
                  type="email"
                  name="username"
                  onChange={this.handleChange}
                />
              </div>
              <div className="field">
                <label className="label">Password: </label>
                <input
                  className="input"
                  type="password"
                  name="password"
                  onChange={this.handleChange}
                />
              </div>
              {
                  (this.state.error &&
                    (<div className="has-text-danger">{this.state.error}</div>)) ||
                    (this.state.success &&
                    (<div className="has-text-success">{this.state.success}</div>))
              }
              <div className="field is-clearfix">
                <button
                  className="button is-primary is-outlined is-pulled-right"
                  type="submit"
                >
                  Login
                </button>
                <button
                  className="button is-primary is-outlined is-pulled-left"
                  type="button" onClick={this.register}
                >
                  Register
                </button>
              </div>
            </div>
          </div>
        </form>
      </>
    ) : (
      <Navigate to="/products" />
    );
  }
}

export default withContext(Login);