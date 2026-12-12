import { Component } from "react";

// React only supports error boundaries as classes. If a 3D scene crashes, the fallback stays on screen.
class SceneBoundary extends Component {
  state = { failed: false };

  static getDerivedStateFromError() {
    return { failed: true };
  }

  render() {
    return this.state.failed ? this.props.fallback : this.props.children;
  }
}

export default SceneBoundary;