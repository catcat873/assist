/**
 * 激活码管理页面
 */
import { useEffect, useState } from 'react';
import {
  Button, Card, Form, Input, InputNumber, message, Modal,
  Popconfirm, Select, Space, Table, Tag,
} from 'antd';
import { PlusOutlined, ReloadOutlined, UserAddOutlined, LockOutlined, UserOutlined } from '@ant-design/icons';
import { licenseApi } from '@/api/license';
import { authApi } from '@/api/auth';
import type { LicenseCodeItem } from '@/types/license';

export const LicensePage = () => {
  const [form] = Form.useForm();
  const [regForm] = Form.useForm();
  const [loading, setLoading] = useState(false);
  const [generating, setGenerating] = useState(false);
  const [items, setItems] = useState<LicenseCodeItem[]>([]);
  const [page, setPage] = useState(1);
  const [size, setSize] = useState(20);
  const [total, setTotal] = useState(0);
  const [regVisible, setRegVisible] = useState(false);
  const [regLoading, setRegLoading] = useState(false);

  const fetchList = async (nextPage = page, nextSize = size) => {
    setLoading(true);
    try {
      const data = await licenseApi.list({ page: nextPage, size: nextSize });
      setItems(data.items || []);
      setTotal(data.total || 0);
      setPage(data.page || nextPage);
      setSize(data.size || nextSize);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchList(1, 20);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const handleGenerate = async () => {
    try {
      const values = await form.validateFields();
      setGenerating(true);
      const result = await licenseApi.generate(values);
      message.success(`生成成功，共 ${result.count} 条`);
      fetchList(1, size);
    } catch (error) {
      console.error(error);
    } finally {
      setGenerating(false);
    }
  };

  const handleDisable = async (code: string) => {
    await licenseApi.disable(code);
    message.success('已禁用');
    fetchList(page, size);
  };

  const handleEnable = async (code: string) => {
    await licenseApi.enable(code);
    message.success('已启用');
    fetchList(page, size);
  };

  const handleRegister = async () => {
    try {
      const values = await regForm.validateFields();
      if (values.password !== values.confirm) {
        message.error('两次密码不一致');
        return;
      }
      setRegLoading(true);
      await authApi.register(values.username, values.password);
      message.success(`账号 "${values.username}" 注册成功`);
      regForm.resetFields();
      setRegVisible(false);
    } catch {
      // 错误已在 client.ts 拦截器里处理
    } finally {
      setRegLoading(false);
    }
  };

  const columns = [
    { title: 'ID', dataIndex: 'id', key: 'id', width: 80 },
    { title: '激活码', dataIndex: 'code', key: 'code', width: 220 },
    {
      title: '状态',
      key: 'status',
      width: 120,
      render: (_: unknown, row: LicenseCodeItem) => {
        const map: Record<string, { color: string; text: string }> = {
          unused: { color: 'blue', text: '未激活' },
          active: { color: 'green', text: `生效中(${row.remaining_days}天)` },
          expired: { color: 'orange', text: '已过期' },
          disabled: { color: 'red', text: '已禁用' },
        };
        const val = map[row.status] || { color: 'default', text: row.status };
        return <Tag color={val.color}>{val.text}</Tag>;
      },
    },
    { title: '套餐', dataIndex: 'plan', key: 'plan', width: 100 },
    { title: '有效天数', dataIndex: 'duration_days', key: 'duration_days', width: 100 },
    { title: '绑定设备', dataIndex: 'bound_device_id', key: 'bound_device_id', ellipsis: true },
    { title: '到期时间', dataIndex: 'expires_at', key: 'expires_at', width: 220 },
    {
      title: '操作',
      key: 'action',
      width: 160,
      render: (_: unknown, row: LicenseCodeItem) => (
        <Space>
          {row.is_active ? (
            <Popconfirm
              title="确认禁用该激活码？"
              okText="确定"
              cancelText="取消"
              onConfirm={() => handleDisable(row.code)}
            >
              <Button size="small" danger>
                禁用
              </Button>
            </Popconfirm>
          ) : (
            <Button size="small" type="primary" onClick={() => handleEnable(row.code)}>
              启用
            </Button>
          )}
        </Space>
      ),
    },
  ];

  return (
    <div>
      <Card
        title="激活码生成"
        extra={
          <Space>
            <Button
              icon={<UserAddOutlined />}
              onClick={() => { regForm.resetFields(); setRegVisible(true); }}
            >
              注册新账号
            </Button>
            <Button icon={<ReloadOutlined />} onClick={() => fetchList(page, size)} loading={loading}>
              刷新
            </Button>
          </Space>
        }
      >
        <Form form={form} layout="inline" initialValues={{ count: 1, duration_days: 30, plan: 'month' }}>
          <Form.Item
            name="count"
            label="生成数量"
            rules={[{ required: true, message: '请输入数量' }]}
          >
            <InputNumber min={1} max={200} />
          </Form.Item>
          <Form.Item
            name="duration_days"
            label="有效天数"
            rules={[{ required: true, message: '请输入天数' }]}
          >
            <InputNumber min={1} max={3650} />
          </Form.Item>
          <Form.Item
            name="plan"
            label="套餐"
            rules={[{ required: true, message: '请选择套餐' }]}
          >
            <Select
              style={{ width: 140 }}
              options={[
                { label: 'month', value: 'month' },
                { label: 'year', value: 'year' },
              ]}
            />
          </Form.Item>
          <Form.Item>
            <Button
              type="primary"
              icon={<PlusOutlined />}
              loading={generating}
              onClick={handleGenerate}
            >
              生成激活码
            </Button>
          </Form.Item>
        </Form>
      </Card>

      <Card title="激活码列表" style={{ marginTop: 16 }}>
        <Table
          rowKey="id"
          columns={columns}
          dataSource={items}
          loading={loading}
          pagination={{
            current: page,
            pageSize: size,
            total,
            showSizeChanger: true,
            onChange: (p, s) => fetchList(p, s),
            showTotal: (t) => `共 ${t} 条`,
          }}
        />
      </Card>

      {/* 注册新账号弹窗 */}
      <Modal
        title="注册新账号"
        open={regVisible}
        onOk={handleRegister}
        onCancel={() => setRegVisible(false)}
        okText="注册"
        cancelText="取消"
        confirmLoading={regLoading}
        destroyOnClose
      >
        <Form form={regForm} layout="vertical" style={{ marginTop: 16 }}>
          <Form.Item
            name="username"
            label="用户名"
            rules={[
              { required: true, message: '请输入用户名' },
              { min: 3, message: '用户名至少3个字符' },
            ]}
          >
            <Input prefix={<UserOutlined />} placeholder="用户名（至少3个字符）" />
          </Form.Item>
          <Form.Item
            name="password"
            label="密码"
            rules={[
              { required: true, message: '请输入密码' },
              { min: 6, message: '密码至少6个字符' },
            ]}
          >
            <Input.Password prefix={<LockOutlined />} placeholder="密码（至少6个字符）" />
          </Form.Item>
          <Form.Item
            name="confirm"
            label="确认密码"
            rules={[{ required: true, message: '请再次输入密码' }]}
          >
            <Input.Password prefix={<LockOutlined />} placeholder="再次输入密码" />
          </Form.Item>
        </Form>
      </Modal>
    </div>
  );
};
