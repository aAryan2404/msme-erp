import { Layout, Typography } from "antd";

const { Header, Content } = Layout;

// Placeholder shell - proves the build/PWA/AntD wiring works end to end.
// Real routing (login, HR/attendance screens, notification center) lands
// once the backend has endpoints beyond auth for this app to call.
export default function App() {
  return (
    <Layout style={{ minHeight: "100vh" }}>
      <Header style={{ color: "white" }}>MSME ERP - Admin</Header>
      <Content style={{ padding: 24 }}>
        <Typography.Title level={3}>Scaffold running</Typography.Title>
        <Typography.Paragraph>
          This is the admin/HR dashboard shell. Nothing is wired to the backend yet.
        </Typography.Paragraph>
      </Content>
    </Layout>
  );
}
